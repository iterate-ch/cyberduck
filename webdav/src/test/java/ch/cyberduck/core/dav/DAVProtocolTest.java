package ch.cyberduck.core.dav;

import ch.cyberduck.core.Credentials;
import ch.cyberduck.core.Host;
import ch.cyberduck.core.LoginOptions;
import ch.cyberduck.core.Scheme;
import ch.cyberduck.core.preferences.HostPreferencesFactory;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DAVProtocolTest {

    @Test
    public void testNTLMPreflight() {
        assertTrue(HostPreferencesFactory.get(new Host(new DAVProtocol())).getBoolean("request.unauthorized.ntlm.preflight"));
    }

    @Test
    public void testPrefix() {
        assertEquals("ch.cyberduck.core.dav.DAV", new DAVProtocol().getPrefix());
    }

    @Test
    public void testConfigurable() {
        assertTrue(new DAVProtocol().isHostnameConfigurable());
        assertTrue(new DAVProtocol().isPortConfigurable());
    }

    @Test
    public void testSchemes() {
        assertTrue(Arrays.asList(new DAVProtocol().getSchemes()).contains(Scheme.http.name()));
    }

    @Test
    public void testValidateCredentialsEmpty() {
        Credentials c = new Credentials("user", "");
        assertTrue(c.validate(new DAVProtocol(), new LoginOptions(new DAVProtocol())));
    }

    @Test
    public void testValidateCredentialsBlank() {
        Credentials c = new Credentials("user", " ");
        assertTrue(c.validate(new DAVProtocol(), new LoginOptions(new DAVProtocol())));
    }
}
