package ch.cyberduck.core.sftp.openssh;

/*
 * Copyright (c) 2002-2025 iterate GmbH. All rights reserved.
 * https://cyberduck.io/
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */

import ch.cyberduck.core.Local;
import ch.cyberduck.core.sftp.openssh.config.errors.InvalidTokenException;
import ch.cyberduck.core.sftp.openssh.config.transport.OpenSshConfig;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class OpenSshConfigTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void testIncludeAbsolutePath() throws Exception {
        final File config = tmp.newFile("config-include-absolute");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Include " + Paths.get("src/test/resources/openssh/include-a").toAbsolutePath() + "\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        final OpenSshConfig.Host host = sshConfig.lookup("include-host-a");
        assertEquals("host-a.example.com", host.getHostName());
        assertEquals("auser", host.getUser());
        assertEquals(2222, host.getPort());
    }

    @Test
    public void testIncludeAbsolutePathWithWildcard() throws Exception {
        final File config = tmp.newFile("config-include-absolute-glob");
        final String dir = Paths.get("src/test/resources/openssh").toAbsolutePath().toString();
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Include " + dir + "/include-*\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        final OpenSshConfig.Host hostA = sshConfig.lookup("include-host-a");
        assertEquals("host-a.example.com", hostA.getHostName());
        assertEquals("auser", hostA.getUser());
        final OpenSshConfig.Host hostB = sshConfig.lookup("include-host-b");
        assertEquals("host-b.example.com", hostB.getHostName());
        assertEquals("buser", hostB.getUser());
    }

    @Test
    public void testInclude() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-include"));
        final OpenSshConfig.Host host = config.lookup("include-host-a");
        assertEquals("host-a.example.com", host.getHostName());
        // First-match-wins: User from the included Host block takes precedence over Match host block
        assertEquals("auser", host.getUser());
        assertEquals(2222, host.getPort());
        // Match host applies to the HostName from the included file and sets IdentityFile
        assertEquals("~/.ssh/match-key", host.getIdentityFile());
        // Hosts from the main config are available after missing and recursive includes
        final OpenSshConfig.Host main = config.lookup("main-host");
        assertEquals("main.example.com", main.getHostName());
        assertEquals("mainuser", main.getUser());
        assertNull(main.getIdentityFile());
    }

    @Test
    public void testIncludeGlob() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-include-glob"));
        final OpenSshConfig.Host hostA = config.lookup("include-host-a");
        assertEquals("host-a.example.com", hostA.getHostName());
        assertEquals("auser", hostA.getUser());
        // Global option from include-identityagent matched by the wildcard
        assertEquals("/run/ssh-agent.sock", hostA.getIdentityAgent());
        final OpenSshConfig.Host hostB = config.lookup("include-host-b");
        assertEquals("host-b.example.com", hostB.getHostName());
        assertEquals("buser", hostB.getUser());
        assertEquals("/run/ssh-agent.sock", hostB.getIdentityAgent());
    }

    @Test
    public void testSecurityKeyProvider() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-securitykey"));
        assertEquals("/opt/homebrew/lib/sk-libfido2.dylib", config.lookup("token.example.com").getSecurityKeyProvider());
        // Inherited from wildcard host
        assertEquals("/usr/lib/ssh-keychain.dylib", config.lookup("other.example.com").getSecurityKeyProvider());
    }

    @Test
    public void testIncludeWithinBlock() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-include-block"));
        // First appearance takes precedence. Host block in main config before include
        final OpenSshConfig.Host mainHost = config.lookup("include-host-b");
        assertEquals("override", mainHost.getUser());
        assertEquals("host-b.example.com", mainHost.getHostName());
        // Include is within the Host include-host-b block, blocks from included files never apply to other hosts
        final OpenSshConfig.Host includedHost = config.lookup("include-host-a");
        assertEquals("override", includedHost.getUser());
        assertEquals("include-host-a", includedHost.getHostName());
        assertEquals("SSH2", includedHost.getIdentityAgent());
        // Options from a file included in a Host block apply to that host
        assertEquals("/run/ssh-agent.sock", config.lookup("first").getIdentityAgent());
        assertEquals("SSH_AUTH_SOCK", config.lookup("with-agent").getIdentityAgent());
        assertEquals("/run/ssh-agent.sock", config.lookup("test-wildcard").getIdentityAgent());
        // Host * with include precedes Host second
        assertEquals("/run/ssh-agent.sock", config.lookup("second").getIdentityAgent());
        // Options following an Include directive apply after the blocks from the included file
        assertEquals("included", config.lookup("foo").getUser());
        assertEquals("main", config.lookup("bar").getUser());
    }

    @Test
    public void testPKCS11Provider() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-pkcs11"));
        assertEquals("/opt/homebrew/lib/opensc-pkcs11.so", config.lookup("token.example.com").getPKCS11Provider());
        // Inherited from wildcard host
        assertEquals("/usr/lib/ssh-keychain.dylib", config.lookup("other.example.com").getPKCS11Provider());
    }

    @Test
    public void testMatchHost() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-match"));
        // Glob pattern
        final OpenSshConfig.Host glob = config.lookup("foo.example.com");
        assertEquals("matchuser", glob.getUser());
        assertEquals(2222, glob.getPort());
        assertNull(glob.getIdentityFile());
        // Exact pattern
        assertEquals("~/.ssh/exact-key", config.lookup("exact.example.com").getIdentityFile());
        // excluded.example.com matches *.example.com but is negated in the third block
        assertNull(config.lookup("excluded.example.com").getIdentityAgent());
        assertEquals("~/.ssh/agent.sock", config.lookup("other.example.com").getIdentityAgent());
        // Host outside *.example.com should not pick up any Match host settings
        final OpenSshConfig.Host unrelated = config.lookup("unrelated.org");
        assertNull(unrelated.getUser());
        assertEquals(-1, unrelated.getPort());
        // Original host criteria are matched against the name given, not after substitution by the Hostname option
        assertEquals("orig", config.lookup("original").getUser());
        assertNull(config.lookup("original.example.org").getUser());
        // A pattern list with only negated patterns never matches
        final OpenSshConfig.Host negated = config.lookup("bar", "bob");
        assertNull(negated.getUser());
        assertEquals(-1, negated.getPort());
        assertNull(negated.getIdentityAgent());
    }

    @Test
    public void testMatchUser() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-match"));
        assertEquals(9999, config.lookup("any.host", "alice").getPort());
        assertEquals(-1, config.lookup("any.host", "bob").getPort());
        // Without a user given, Match user is evaluated against the user configured by preceding blocks
        assertEquals(9999, config.lookup("configured").getPort());
        // Without a user given or configured, Match user is evaluated against the local user
        assertEquals(-1, config.lookup("unconfigured").getPort());
    }

    @Test
    public void testMatchHostAndUser() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-match"));
        // All criteria must match
        assertEquals("~/.ssh/combined-key", config.lookup("foo.example.com", "alice").getIdentityFile());
        assertNull(config.lookup("unrelated.org", "alice").getIdentityFile());
        assertNull(config.lookup("foo.example.com", "bob").getIdentityFile());
    }

    @Test
    public void testProxyCommand() throws Exception {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config"));
        // Tokens are substituted with the HostName, the configured user and the default port
        assertEquals("ssh -W internal-hostname:22 bastion.example.org", config.lookup("proxycommand-host").getProxyCommand());
        // Port and user given override the configuration
        assertEquals("ssh -W internal-hostname:2222 bastion.example.org", config.lookup("proxycommand-host", "alice", 2222).getProxyCommand());
        // ProxyCommand none disables any inherited proxy command
        assertNull(config.lookup("proxycommand-none").getProxyCommand());
        assertNull(config.lookup("server2").getProxyCommand());
    }

    @Test
    public void testWildcard() throws Exception {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-wildcard"));
        assertEquals("one", config.lookup("one").getUser());
        // First appearance takes precedence over the later Host two block
        assertEquals("wildcard", config.lookup("two").getUser());
        // Explicit `none` is not overridden by the wildcard block
        final OpenSshConfig.Host disabled = config.lookup("x");
        assertEquals("", disabled.getIdentityAgent());
        assertNull(disabled.getProxyJump());
        assertNull(disabled.getProxyCommand());
        final OpenSshConfig.Host other = config.lookup("y");
        assertEquals("/other.sock", other.getIdentityAgent());
        assertEquals("bastion", other.getProxyJump());
        assertEquals("ssh -W y:22 bastion.example.org", other.getProxyCommand());
    }

    @Test
    public void testGlobalOptions() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-global"));
        final OpenSshConfig.Host host = config.lookup("x");
        // Options before the first Host or Match block apply to all hosts
        assertEquals("global", host.getUser());
        assertEquals("/global.sock", host.getIdentityAgent());
        // Option before the first Host block in an included file
        assertEquals(2201, host.getPort());
        // Match all
        assertEquals("publickey", host.getPreferredAuthentications());
        // Options following an Include directive apply after the blocks from the included file
        assertEquals("included", config.lookup("foo").getUser());
        assertEquals("global", config.lookup("bar").getUser());
    }

    @Test
    public void testLoneQuote() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config"));
        assertEquals("\"", config.lookup("quote").getUser());
        // Parsing continues after the lone quote
        assertEquals("alice", config.lookup("comment").getUser());
    }

    @Test
    public void testInvalidPattern() {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config-match"));
        // Invalid patterns never match, remaining patterns of the list are evaluated
        final OpenSshConfig.Host host = config.lookup("invalid-pattern");
        assertEquals("invalid", host.getUser());
        assertEquals(-1, host.getPort());
        // A negated invalid pattern does not exclude
        assertEquals("~/.ssh/invalid-key", host.getIdentityFile());
        assertNull(config.lookup("[[:invalid:]]").getUser());
    }

    @Test
    public void testTrailingComment() throws Exception {
        final OpenSshConfig config = new OpenSshConfig(new Local("src/test/resources", "openssh/config"));
        final OpenSshConfig.Host host = config.lookup("comment");
        assertEquals("alice", host.getUser());
        // Quoted arguments are not truncated
        assertEquals("/tmp/a # b", host.getIdentityAgent());
        assertEquals("a # b", host.getHostName());
        // Escaped space before # within argument
        assertEquals("/tmp/a #b.pem", host.getIdentityFile());
        // The command is passed to the user's shell unmodified
        assertEquals("nc a # b 22 # passed to the shell", host.getProxyCommand());
        // Option with only a comment is ignored, # within an argument is kept
        assertEquals("bob#alice", config.lookup("comment-only").getUser());
    }

    @Test
    public void testEscapedSpaceInPaths() throws Exception {
        final File config = tmp.newFile("config-escaped-space");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host escaped\n");
            w.write("  IdentityFile ~/.ssh/lorem\\ ipsum.pem\n");
            w.write("  IdentityAgent ~/agent\\ dir/sock\n");
            w.write("Host quoted\n");
            w.write("  IdentityFile \"~/.ssh/lorem ipsum.pem\"\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        assertEquals("~/.ssh/lorem ipsum.pem", sshConfig.lookup("escaped").getIdentityFile());
        assertEquals("~/agent dir/sock", sshConfig.lookup("escaped").getIdentityAgent());
        assertEquals("~/.ssh/lorem ipsum.pem", sshConfig.lookup("quoted").getIdentityFile());
    }

    @Test
    public void testEscapedSpaceInInclude() throws Exception {
        final File dir = tmp.newFolder("my configs");
        try(final FileWriter w = new FileWriter(new File(dir, "extra"))) {
            w.write("Host included\n  User bob\n");
        }
        final File config = tmp.newFile("config-include-escaped");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Include " + dir.getAbsolutePath().replace(" ", "\\ ") + "/extra\n");
        }
        assertEquals("bob", new OpenSshConfig(new Local(config.getAbsolutePath())).lookup("included").getUser());
    }

    @Test
    public void testUnknownEscapeKeptForWindowsPath() throws Exception {
        final File config = tmp.newFile("config-windows-path");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host win\n  IdentityFile C:\\Users\\me\\.ssh\\id_rsa\n");
        }
        assertEquals("C:\\Users\\me\\.ssh\\id_rsa", new OpenSshConfig(new Local(config.getAbsolutePath())).lookup("win").getIdentityFile());
    }

    @Test
    public void testHostNameToken() throws Exception {
        final File config = tmp.newFile("config-hostname-token");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host 192.168.1.1 192.168.1.2\n" +
                    "    User root\n" +
                    "    HostName %h\n" +
                    "Host *.*\n" +
                    "    HostName %h\n" +
                    "Host *\n" +
                    "    HostName %h.example.com\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        assertEquals("192.168.1.2", sshConfig.lookup("192.168.1.2").getHostName());
        assertEquals("root", sshConfig.lookup("192.168.1.2").getUser());
        assertEquals("foo.bar.com", sshConfig.lookup("foo.bar.com").getHostName());
        assertEquals("foo.example.com", sshConfig.lookup("foo").getHostName());
    }

    @Test
    public void testHostNameTokenMatchHost() throws Exception {
        final File config = tmp.newFile("config-hostname-token-match");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host *\n" +
                    "    HostName %h.example.com\n" +
                    "Match host *.example.com\n" +
                    "    User matched\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        final OpenSshConfig.Host host = sshConfig.lookup("foo");
        assertEquals("foo.example.com", host.getHostName());
        assertEquals("matched", host.getUser());
    }

    @Test
    public void testProxyCommandTokens() throws Exception {
        final File config = tmp.newFile("config-proxycommand-tokens");
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host alias\n" +
                    "    HostName %h.example.com\n" +
                    "    User configured\n" +
                    "    Port 2200\n" +
                    "    ProxyCommand cloudflared access ssh --hostname %h --alias %n --port %p --user %r\n" +
                    "Host percent\n" +
                    "    ProxyCommand echo 100%% >&2; echo %%h %%p %%r %%%h %%k; nc %h %p\n");
        }
        final OpenSshConfig sshConfig = new OpenSshConfig(new Local(config.getAbsolutePath()));
        assertEquals("cloudflared access ssh --hostname alias.example.com --alias alias --port 2200 --user configured",
                sshConfig.lookup("alias").getProxyCommand());
        assertEquals("cloudflared access ssh --hostname alias.example.com --alias alias --port 22 --user fred",
                sshConfig.lookup("alias", "fred", 22).getProxyCommand());
        // Escaped percent sign is not misread as a token
        assertEquals("echo 100% >&2; echo %h %p %r %percent %k; nc percent 22",
                sshConfig.lookup("percent", "fred", 22).getProxyCommand());
    }

    private OpenSshConfig proxyCommandConfig() throws Exception {
        final File config = tmp.newFile();
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host user-*\n" +
                    "    User configured user$\n" +
                    "    ProxyCommand cloudflared access ssh --hostname %h --user %r\n" +
                    "Host alias-*\n" +
                    "    HostName internal.example.org\n" +
                    "    ProxyCommand nc %h %p # %n\n" +
                    "Host noop-*\n" +
                    "    ProxyCommand nc internal.example.org %p\n" +
                    "Host *\n" +
                    "    ProxyCommand nc %h %p\n");
        }
        return new OpenSshConfig(new Local(config.getAbsolutePath()));
    }

    @Test
    public void testProxyCommandRefusesHostnameWithShellSyntax() throws Exception {
        final OpenSshConfig config = proxyCommandConfig();
        assertEquals("nc internal.example.org 22", config.lookup("internal.example.org").getProxyCommand());
        assertEquals("nc 10.0.0.1 22", config.lookup("10.0.0.1").getProxyCommand());
        assertEquals("nc fe80::1 22", config.lookup("fe80::1").getProxyCommand());
        assertEquals("nc host_name.example.org. 22", config.lookup("host_name.example.org.").getProxyCommand());
        assertEquals("nc xn--bcher-kva.example 22", config.lookup("xn--bcher-kva.example").getProxyCommand());
        for(String hostname : new String[]{
                "internal.example; touch /tmp/cyberduck_poc; #",
                "internal.example & echo poc > %TEMP%\\cyberduck_poc & rem",
                "-oProxyCommand=id",
                "example.org`id`",
                "$(id).example.org",
                "x$IFS-oProxyCommand=id",
                "example.org id",
                "example.org\nid",
                "example.org|id",
                "%PATH%",
                "example.org^",
                "example.org*",
                "~example.org",
                "[::1]",
                // Non-ASCII is refused as best-fit mapping on Windows can turn it into quotes or separators
                "bücher.example",
                "example\u02BAorg",
                "\uFF45xample.org"
        }) {
            final InvalidTokenException e = assertThrows(hostname, InvalidTokenException.class, () -> config.lookup(hostname).getProxyCommand());
            assertEquals(hostname, e.getValue());
        }
    }

    @Test
    public void testProxyCommandRefusesOriginalHostnameWithShellSyntax() throws Exception {
        final OpenSshConfig config = proxyCommandConfig();
        assertEquals("nc internal.example.org 22 # alias-a", config.lookup("alias-a").getProxyCommand());
        // %h is the HostName from the configuration and trusted but %n is the name given
        assertThrows(InvalidTokenException.class, () -> config.lookup("alias-a;id").getProxyCommand());
    }

    @Test
    public void testProxyCommandRefusesUsernameWithShellSyntax() throws Exception {
        final OpenSshConfig config = proxyCommandConfig();
        assertEquals("cloudflared access ssh --hostname user-a --user fred", config.lookup("user-a", "fred", 22).getProxyCommand());
        assertEquals("cloudflared access ssh --hostname user-a --user ec2-user", config.lookup("user-a", "ec2-user", 22).getProxyCommand());
        assertEquals("cloudflared access ssh --hostname user-a --user user@example.org", config.lookup("user-a", "user@example.org", 22).getProxyCommand());
        assertEquals("cloudflared access ssh --hostname user-a --user DOMAIN\\user", config.lookup("user-a", "DOMAIN\\user", 22).getProxyCommand());
        for(String username : new String[]{
                "-oProxyCommand=id",
                // sh removes the backslash leaving a leading dash
                "\\--help",
                "\\-oProxyCommand=id",
                "\\\\-oProxyCommand=id",
                "fred;id",
                "fred`id`",
                "$(id)",
                "fred|id",
                "first last",
                "fred -oProxyCommand=id",
                "x$IFS-oProxyCommand=id",
                "fred*",
                "fred?",
                "~fred",
                "fred!",
                "%PATH%",
                "fred^",
                "fred\\",
                "fred\nid",
                "fred'",
                "fred\"",
                "jürgen",
                "fred\u02BA",
                "\uFF46red"
        }) {
            final InvalidTokenException e = assertThrows(username, InvalidTokenException.class, () -> config.lookup("user-a", username, 22).getProxyCommand());
            assertEquals(username, e.getValue());
        }
    }

    @Test
    public void testProxyCommandChecksHostNameIncludingNameGiven() throws Exception {
        final File file = tmp.newFile();
        try(final FileWriter w = new FileWriter(file)) {
            w.write("Host *\n" +
                    "    HostName %h.example.org\n" +
                    "    ProxyCommand nc %h %p\n");
        }
        final OpenSshConfig config = new OpenSshConfig(new Local(file.getAbsolutePath()));
        assertEquals("nc a.example.org 22", config.lookup("a").getProxyCommand());
        assertThrows(InvalidTokenException.class, () -> config.lookup("a;id;").getProxyCommand());
    }

    @Test
    public void testProxyCommandTrustsConfiguredUser() throws Exception {
        final OpenSshConfig config = proxyCommandConfig();
        // User from the configuration is not checked, same as in OpenSSH
        assertEquals("cloudflared access ssh --hostname user-a --user configured user$", config.lookup("user-a").getProxyCommand());
        // Login name copied to the bookmark from the configuration
        assertEquals("cloudflared access ssh --hostname user-a --user configured user$", config.lookup("user-a", "configured user$", 22).getProxyCommand());
        // A different login name given is checked
        assertThrows(InvalidTokenException.class, () -> config.lookup("user-a", "configured user$;id", 22).getProxyCommand());
    }

    @Test
    public void testProxyCommandChecksSubstitutedValuesOnly() throws Exception {
        final OpenSshConfig config = proxyCommandConfig();
        // Username is not checked when the command has no %r
        for(String username : new String[]{"first last", "svc$", "user+tag", "o'neil"}) {
            assertEquals("nc internal.example.org 22", config.lookup("internal.example.org", username, 22).getProxyCommand());
        }
        // Hostname is not checked when the command has no %h or %n
        assertEquals("nc internal.example.org 22", config.lookup("noop-a b").getProxyCommand());
        assertEquals("nc internal.example.org 22", config.lookup("noop-a;id", "o'neil", 22).getProxyCommand());
    }

    @Test
    public void testProxyCommandRefusesUnknownToken() throws Exception {
        final File file = tmp.newFile();
        try(final FileWriter w = new FileWriter(file)) {
            w.write("Host home\n" +
                    "    ProxyCommand ssh -i %d/.ssh/key -W %h:%p bastion\n" +
                    "Host path\n" +
                    "    ProxyCommand nc %h %p %PATH%\n" +
                    "Host trailing\n" +
                    "    ProxyCommand nc %h %p %\n" +
                    "Host escaped\n" +
                    "    ProxyCommand nc %h %p %%d %%\n");
        }
        final OpenSshConfig config = new OpenSshConfig(new Local(file.getAbsolutePath()));
        // Tokens not accepted by ProxyCommand fail as in OpenSSH instead of running the command with the literal token
        final InvalidTokenException e = assertThrows(InvalidTokenException.class, () -> config.lookup("home").getProxyCommand());
        assertEquals("ssh -i %d/.ssh/key -W %h:%p bastion", e.getValue());
        assertThrows(InvalidTokenException.class, () -> config.lookup("path").getProxyCommand());
        assertThrows(InvalidTokenException.class, () -> config.lookup("trailing").getProxyCommand());
        assertEquals("nc escaped 22 %d %", config.lookup("escaped").getProxyCommand());
    }

    @Test
    public void testHostNameUnknownTokenIgnored() throws Exception {
        final File file = tmp.newFile();
        try(final FileWriter w = new FileWriter(file)) {
            w.write("Host alias\n" +
                    "    HostName %p.example.org\n" +
                    "    ProxyCommand nc %h %p\n" +
                    "Host trailing\n" +
                    "    HostName example.org%\n");
        }
        final OpenSshConfig config = new OpenSshConfig(new Local(file.getAbsolutePath()));
        // HostName only accepts %% and %h. The option is ignored rather than resolving a name with a literal token
        assertEquals("alias", config.lookup("alias").getHostName());
        // The name given replaces the HostName and is checked when substituted
        assertEquals("nc alias 22", config.lookup("alias").getProxyCommand());
        assertEquals("trailing", config.lookup("trailing").getHostName());
    }
}
