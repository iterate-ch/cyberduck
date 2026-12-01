package ch.cyberduck.core.sftp.openssh;

/*
 * Copyright (c) 2002-2020 iterate GmbH. All rights reserved.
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

import ch.cyberduck.core.Host;
import ch.cyberduck.core.Local;
import ch.cyberduck.core.exception.ProxyException;
import ch.cyberduck.core.sftp.SFTPProtocol;
import ch.cyberduck.core.sftp.openssh.config.transport.OpenSshConfig;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileWriter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class OpenSSHJumpHostConfiguratorTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void testJumpHostAlias() {
        OpenSSHJumpHostConfigurator c = new OpenSSHJumpHostConfigurator(new OpenSshConfig(
            new Local("src/test/resources", "openssh/config")));
        final Host jumpHost = c.getJumphost("remote-host-nickname");
        assertEquals("bastion-hostname", jumpHost.getHostname());
        assertEquals("user1", jumpHost.getCredentials().getUsername());
        assertEquals(2222, jumpHost.getPort());
    }

    @Test
    public void testJumpHost() {
        OpenSSHJumpHostConfigurator c = new OpenSSHJumpHostConfigurator(new OpenSshConfig(
            new Local("src/test/resources", "openssh/config")));
        final Host jumpHost = c.getJumphost("server2");
        assertEquals("jumphost1.example.org", jumpHost.getHostname());
        assertEquals("user1", jumpHost.getCredentials().getUsername());
        assertEquals(22, jumpHost.getPort());
    }

    @Test
    public void testProxyCommand() throws Exception {
        OpenSSHJumpHostConfigurator c = new OpenSSHJumpHostConfigurator(new OpenSshConfig(
            new Local("src/test/resources", "openssh/config")));
        assertEquals("ssh -W internal-hostname:2222 bastion.example.org", c.getProxyCommand(new Host(new SFTPProtocol(), "proxycommand-host", 2222)));
        assertNull(c.getProxyCommand(new Host(new SFTPProtocol(), "proxycommand-none")));
        assertNull(c.getProxyCommand(new Host(new SFTPProtocol(), "server2")));
        assertNull(c.getProxyCommand(new Host(new SFTPProtocol())));
    }

    @Test
    public void testProxyCommandRefusesHostnameWithShellSyntax() throws Exception {
        final File config = tmp.newFile();
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host *\n    ProxyCommand nc %h %p\n");
        }
        final OpenSSHJumpHostConfigurator c = new OpenSSHJumpHostConfigurator(new OpenSshConfig(new Local(config.getAbsolutePath())));
        assertEquals("nc internal.example 22", c.getProxyCommand(new Host(new SFTPProtocol(), "internal.example", 22)));
        assertThrows(ProxyException.class, () -> c.getProxyCommand(new Host(new SFTPProtocol(), "internal.example; touch /tmp/cyberduck_poc; #", 22)));
    }

    @Test
    public void testProxyCommandTrustsConfiguredUser() throws Exception {
        final File config = tmp.newFile();
        try(final FileWriter w = new FileWriter(config)) {
            w.write("Host *\n    User first last\n    ProxyCommand cloudflared access ssh --hostname %h --user %r\n");
        }
        final OpenSshConfig configuration = new OpenSshConfig(new Local(config.getAbsolutePath()));
        final OpenSSHJumpHostConfigurator c = new OpenSSHJumpHostConfigurator(configuration);
        final Host bookmark = new Host(new SFTPProtocol(), "internal.example", 22);
        // Username copied to the bookmark from the configuration
        bookmark.setCredentials(new OpenSSHCredentialsConfigurator(configuration).configure(bookmark));
        assertEquals("first last", bookmark.getCredentials().getUsername());
        assertEquals("cloudflared access ssh --hostname internal.example --user first last", c.getProxyCommand(bookmark));
        bookmark.getCredentials().setUsername("first last;id");
        assertThrows(ProxyException.class, () -> c.getProxyCommand(bookmark));
    }
}
