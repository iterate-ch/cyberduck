/*
 *  Copyright (c) 2005 David Kocher. All rights reserved.
 *  http://cyberduck.ch/
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  Bug fixes, suggestions and comments should be sent to:
 *  dkocher@cyberduck.ch
 */

#import "SystemConfigurationProxy.h"
#import <JavaNativeFoundation/JNFString.h>

JNIEXPORT jboolean JNICALL Java_ch_cyberduck_core_proxy_SystemConfigurationProxy_usePassiveFTPNative(JNIEnv *env, jobject this)
{
JNF_COCOA_ENTER(env);
	return [Proxy usePassiveFTP];
JNF_COCOA_EXIT(env);
}

JNIEXPORT jstring JNICALL Java_ch_cyberduck_core_proxy_SystemConfigurationProxy_findNative(JNIEnv *env, jobject this, jstring target)
{
JNF_COCOA_ENTER(env);
    NSString *uri = [Proxy find:JNFJavaToNSString(env, target)];
    if(nil == uri) {
        return NULL;
    }
	return (*env)->NewStringUTF(env, [uri UTF8String]);
JNF_COCOA_EXIT(env);
}

JNIEXPORT jstring JNICALL Java_ch_cyberduck_core_proxy_SystemConfigurationProxy_findAutoConfigurationURLNative(JNIEnv *env, jobject this, jstring location, jstring target)
{
JNF_COCOA_ENTER(env);
    NSArray *proxies = [Proxy executeAutoConfigurationURL:[NSURL URLWithString:JNFJavaToNSString(env, location)]
                                                   target:[NSURL URLWithString:JNFJavaToNSString(env, target)]];
    NSString *uri = [Proxy select:proxies];
    if(nil == uri) {
        return NULL;
    }
    return (*env)->NewStringUTF(env, [uri UTF8String]);
JNF_COCOA_EXIT(env);
}

JNIEXPORT jstring JNICALL Java_ch_cyberduck_core_proxy_SystemConfigurationProxy_findAutoConfigurationScriptNative(JNIEnv *env, jobject this, jstring script, jstring target)
{
JNF_COCOA_ENTER(env);
    NSArray *proxies = [Proxy executeAutoConfigurationScript:JNFJavaToNSString(env, script)
                                                      target:[NSURL URLWithString:JNFJavaToNSString(env, target)]];
    NSString *uri = [Proxy select:proxies];
    if(nil == uri) {
        return NULL;
    }
    return (*env)->NewStringUTF(env, [uri UTF8String]);
JNF_COCOA_EXIT(env);
}

#define PAC_RUN_LOOP_MODE CFSTR("ch.cyberduck.core.proxy.pac")
#define PAC_TIMEOUT_SECONDS 30.0

typedef struct {
    CFArrayRef proxies;
    CFErrorRef error;
    Boolean done;
} PACResult;

static void PACResultCallback(void *client, CFArrayRef proxies, CFErrorRef error)
{
    PACResult *result = (PACResult *)client;
    if(error) {
        result->error = (CFErrorRef)CFRetain(error);
    }
    else if(proxies) {
        result->proxies = (CFArrayRef)CFRetain(proxies);
    }
    result->done = true;
    CFRunLoopStop(CFRunLoopGetCurrent());
}

@implementation Proxy

/**
 * Run PAC source in private run loop mode on the current thread until the callback fires or timeout
 *
 * @return Autoreleased list of proxies or nil on failure
 */
+ (NSArray*)run:(CFRunLoopSourceRef)source result:(PACResult*)result
{
    CFRunLoopRef runLoop = CFRunLoopGetCurrent();
    CFRunLoopAddSource(runLoop, source, PAC_RUN_LOOP_MODE);
    CFAbsoluteTime deadline = CFAbsoluteTimeGetCurrent() + PAC_TIMEOUT_SECONDS;
    while(!result->done) {
        CFTimeInterval remaining = deadline - CFAbsoluteTimeGetCurrent();
        if(remaining <= 0) {
            NSLog(@"Timeout executing proxy auto configuration");
            break;
        }
        CFRunLoopRunInMode(PAC_RUN_LOOP_MODE, remaining, false);
    }
    CFRunLoopRemoveSource(runLoop, source, PAC_RUN_LOOP_MODE);
    CFRunLoopSourceInvalidate(source);
    CFRelease(source);
    if(result->error) {
        NSLog(@"Failure retrieving proxies from auto configuration script: %@", result->error);
        CFRelease(result->error);
        if(result->proxies) {
            CFRelease(result->proxies);
        }
        return nil;
    }
    if(!result->proxies) {
        return nil;
    }
    return [(NSArray *)result->proxies autorelease];
}

+ (NSArray*)executeAutoConfigurationURL:(NSURL*)location target:(NSURL*)target
{
    PACResult result = {NULL, NULL, false};
    CFStreamClientContext context = {0, &result, NULL, NULL, NULL};
    CFRunLoopSourceRef source = CFNetworkExecuteProxyAutoConfigurationURL((CFURLRef)location, (CFURLRef)target, PACResultCallback, &context);
    if(!source) {
        NSLog(@"Failure executing auto configuration script from %@", location);
        return nil;
    }
    return [Proxy run:source result:&result];
}

+ (NSArray*)executeAutoConfigurationScript:(NSString*)script target:(NSURL*)target
{
    PACResult result = {NULL, NULL, false};
    CFStreamClientContext context = {0, &result, NULL, NULL, NULL};
    CFRunLoopSourceRef source = CFNetworkExecuteProxyAutoConfigurationScript((CFStringRef)script, (CFURLRef)target, PACResultCallback, &context);
    if(!source) {
        NSLog(@"Failure executing auto configuration script");
        return nil;
    }
    return [Proxy run:source result:&result];
}

/**
 * @param proxies Result from PAC evaluation ordered optimally for requesting the target
 * @return Proxy URL for first entry or nil when first entry is direct connection
 */
+ (NSString*)select:(NSArray*)proxies
{
    NSEnumerator *enumerator = [proxies objectEnumerator];
    NSDictionary *dict;
    while(nil != (dict = [enumerator nextObject])) {
        if([[dict objectForKey:(NSString *)kCFProxyTypeKey] isEqualToString:(NSString *)kCFProxyTypeNone]) {
            // DIRECT
            return nil;
        }
        NSString *proxyUrl = [Proxy evaluate:dict];
        if(nil != proxyUrl) {
            // Break on first match. The array is ordered optimally for requesting the URL specified.
            return proxyUrl;
        }
    }
    return nil;
}

+ (NSString*)find:(NSString*)targetURL
{
    NSDictionary *defaultConfiguration = (NSDictionary *)CFNetworkCopySystemProxySettings();
    if(!defaultConfiguration) {
        // No proxy settings have been defined
        return nil;
    }
	NSArray *proxyConfigurations = (NSArray *)CFNetworkCopyProxiesForURL((CFURLRef)[NSURL URLWithString:targetURL], (CFDictionaryRef) defaultConfiguration);
    CFRelease(defaultConfiguration);
    if(!proxyConfigurations) {
        // No proxy settings have been defined
        return nil;
    }
    NSEnumerator *enumerator = [proxyConfigurations objectEnumerator];
    NSDictionary *proxyConfiguration;
    while((proxyConfiguration = [enumerator nextObject]) != nil) {
        if(![proxyConfiguration respondsToSelector:@selector(objectForKey:)]) {
            NSLog(@"Invalid proxy configuration");
            continue;
        }
        // Every proxy dictionary has an entry for kCFProxyTypeKey
        if([[proxyConfiguration objectForKey:(NSString *)kCFProxyTypeKey] isEqualToString:(NSString *)kCFProxyTypeNone]) {
            CFRelease(proxyConfigurations);
            return nil;
        }
        // Look for PAC configuration
        if([[proxyConfiguration objectForKey:(NSString *)kCFProxyTypeKey] isEqualToString:(NSString *)kCFProxyTypeAutoConfigurationURL]) {
            // If the type is kCFProxyTypeAutoConfigurationURL, it has an entry for kCFProxyAutoConfigurationURLKey
            NSURL *pacLocation = [proxyConfiguration objectForKey:(NSString *)kCFProxyAutoConfigurationURLKey];
            if(!pacLocation) {
        		NSLog(@"Failure retrieving auto configuration script location from configuration");
                continue;
            }
            // Download and execute script using CFNetwork. Unlike fetching the script with Foundation URL loading, this is
            // not subject to App Transport Security and allows plain HTTP locations commonly used for PAC files
            NSArray *pacProxies = [Proxy executeAutoConfigurationURL:pacLocation target:[NSURL URLWithString:targetURL]];
            if(!pacProxies) {
                continue;
            }
            NSString *proxyUrl = [Proxy select:pacProxies];
            CFRelease(proxyConfigurations);
            return proxyUrl;
        }
        if([[proxyConfiguration objectForKey:(NSString *)kCFProxyTypeKey] isEqualToString:(NSString *)kCFProxyTypeAutoConfigurationJavaScript]) {
            // If the type is kCFProxyTypeAutoConfigurationJavaScript, it has an entry for kCFProxyAutoConfigurationJavaScriptKey
            NSString *pacScript = [proxyConfiguration objectForKey:(NSString *)kCFProxyAutoConfigurationJavaScriptKey];
            if(!pacScript) {
                NSLog(@"Failure retrieving auto configuration script from configuration");
                continue;
            }
            NSArray *pacProxies = [Proxy executeAutoConfigurationScript:pacScript target:[NSURL URLWithString:targetURL]];
            if(!pacProxies) {
                continue;
            }
            NSString *proxyUrl = [Proxy select:pacProxies];
            CFRelease(proxyConfigurations);
            return proxyUrl;
        }
        else {
            NSString *proxyUrl = [Proxy evaluate:proxyConfiguration];
            CFRelease(proxyConfigurations);
            return proxyUrl;
        }
    }
    CFRelease(proxyConfigurations);
    // Empty list
    return nil;
}

+ (NSString*)evaluate:(NSDictionary *) dict
{
    if(nil == dict) {
        return nil;
    }
    if(![dict respondsToSelector:@selector(objectForKey:)]) {
        return nil;
    }
    if(nil == [dict objectForKey:(NSString *)kCFProxyTypeKey]) {
        NSLog(@"Missing kCFProxyTypeKey in proxy configuration");
        return nil;
    }
    if(nil == [dict objectForKey:(NSString *)kCFProxyHostNameKey]) {
        NSLog(@"Missing kCFProxyHostNameKey in proxy configuration");
        return nil;
    }
    if(nil == [dict objectForKey:(NSString *)kCFProxyPortNumberKey]) {
        NSLog(@"Missing kCFProxyPortNumberKey in proxy configuration");
        return nil;
    }
    NSString *type = [dict objectForKey:(NSString *)kCFProxyTypeKey];
    if([[type componentsSeparatedByString:@"kCFProxyType"] count] == 2) {
        return [NSString stringWithFormat:@"%@://%@:%@",
               [[type componentsSeparatedByString:@"kCFProxyType"] objectAtIndex:1],
               [dict objectForKey:(NSString *)kCFProxyHostNameKey],
               [dict objectForKey:(NSString *)kCFProxyPortNumberKey]];
    }
    return nil;
}

+ (BOOL)usePassiveFTP
{
	NSDictionary *proxies = (NSDictionary *)SCDynamicStoreCopyProxies(NULL);
    if(!proxies) return NO;
	BOOL enabled = [[proxies objectForKey:(NSString *)kSCPropNetProxiesFTPPassive] boolValue];
	if (proxies != NULL) {
        CFRelease(proxies);
    }
    return enabled;
}

@end
