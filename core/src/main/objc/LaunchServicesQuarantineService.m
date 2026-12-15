/*
 *  Copyright (c) 2012 David Kocher. All rights reserved.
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

#include <stdio.h>

#import <LaunchServicesQuarantineService.h>
#import <ApplicationServices/ApplicationServices.h>
#import <Foundation/Foundation.h>
#include <sys/xattr.h>
#import <JavaNativeFoundation/JNFString.h>

/**
 * @return URL or string if not a valid URL
 */
static id toURL(NSString* value) {
    NSURL* url = [NSURL URLWithString:value];
    if(url) {
        return url;
    }
    return value;
}

JNIEXPORT jboolean JNICALL Java_ch_cyberduck_core_local_LaunchServicesQuarantineService_setQuarantine(JNIEnv *env, jobject this, jstring path, jstring originUrl, jstring dataUrl)
{
JNF_COCOA_ENTER(env);
    NSURL* url = [NSURL fileURLWithPath:JNFJavaToNSString(env, path)];
    NSMutableDictionary* attrs = [NSMutableDictionary dictionary];
    // Write quarantine attributes. Agent name and bundle identifier are added from the current application
    [attrs setValue:(__bridge NSString*)kLSQuarantineTypeOtherDownload forKey:(__bridge NSString*)kLSQuarantineTypeKey];
    [attrs setValue:toURL(JNFJavaToNSString(env, originUrl)) forKey:(__bridge NSString*)kLSQuarantineOriginURLKey];
    [attrs setValue:toURL(JNFJavaToNSString(env, dataUrl)) forKey:(__bridge NSString*)kLSQuarantineDataURLKey];
    NSError* error = nil;
    // Thread safe replacement for deprecated LSSetItemAttribute
    if(![url setResourceValue:attrs forKey:NSURLQuarantinePropertiesKey error:&error]) {
        NSLog(@"Error writing quarantine attribute for %@. %@", url, error);
        return FALSE;
    }
    return TRUE;
JNF_COCOA_EXIT(env);
    return FALSE;
}

JNIEXPORT jboolean JNICALL Java_ch_cyberduck_core_local_LaunchServicesQuarantineService_setWhereFrom(JNIEnv *env, jobject this, jstring path, jstring dataUrl)
{
JNF_COCOA_ENTER(env);
    NSError* error = nil;
    // Same format as written by MDItemSetAttribute without round trip to metadata server
    NSData* plist = [NSPropertyListSerialization dataWithPropertyList:[NSArray arrayWithObject:JNFJavaToNSString(env, dataUrl)]
                                                               format:NSPropertyListBinaryFormat_v1_0 options:0 error:&error];
    if(!plist) {
        NSLog(@"Error serializing where from attribute. %@", error);
        return FALSE;
    }
    if(setxattr([JNFJavaToNSString(env, path) fileSystemRepresentation], "com.apple.metadata:kMDItemWhereFroms",
                [plist bytes], [plist length], 0, 0) != 0) {
        NSLog(@"Error writing where from attribute. %s", strerror(errno));
        return FALSE;
    }
    return TRUE;
JNF_COCOA_EXIT(env);
    return FALSE;
}
