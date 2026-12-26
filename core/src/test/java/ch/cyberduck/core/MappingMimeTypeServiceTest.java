package ch.cyberduck.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MappingMimeTypeServiceTest {

    @Test
    public void testGetMime() {
        MappingMimeTypeService s = new MappingMimeTypeService();
        assertEquals("text/plain", s.getMime("f.txt"));
        assertEquals("text/plain", s.getMime("f.TXT"));
        assertEquals("video/x-f4v", s.getMime("f.f4v"));
        assertEquals("application/javascript", s.getMime("f.js"));
        assertEquals("video/mp2t", s.getMime("f.ts"));
        assertEquals("application/x-mpegurl", s.getMime("f.m3u8"));
        assertEquals("application/octet-stream", s.getMime("._f.txt"));
    }

    @Test
    public void testAdditionalTypes() {
        final MappingMimeTypeService service = new MappingMimeTypeService();
        assertEquals("application/x-gzip", service.getMime("f.tar.gz"));
        assertEquals("audio/mp4a-latm", service.getMime("f.m4a"));
        assertEquals("image/jp2", service.getMime("f.jp2"));
        assertEquals("video/x-dv", service.getMime("f.dv"));
        assertEquals("application/octet-stream", service.getMime(".txt"));
        assertEquals("application/octet-stream", service.getMime("f."));
        assertEquals("application/octet-stream", service.getMime("f"));
    }
}
