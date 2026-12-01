package ch.cyberduck.core;

import org.junit.Test;

import static org.junit.Assert.*;

public class DescriptiveUrlBagTest {

    @Test
    public void testFilter() {
        final DescriptiveUrlBag list = new DescriptiveUrlBag();
        final DescriptiveUrl url = new DescriptiveUrl("http://example.net");
        list.add(url);
        assertTrue(list.filter(DescriptiveUrl.Type.provider).isEmpty());
        assertTrue(list.filter(DescriptiveUrl.Type.cdn).isEmpty());
        assertFalse(list.filter(DescriptiveUrl.Type.http).isEmpty());
        assertFalse(list.filter(DescriptiveUrl.Type.provider, DescriptiveUrl.Type.http).isEmpty());
        assertEquals(DescriptiveUrl.EMPTY, list.find(DescriptiveUrl.Type.provider));
        assertEquals(url, list.find(DescriptiveUrl.Type.http));
    }

    @Test
    public void testFind() {
        final DescriptiveUrlBag list = new DescriptiveUrlBag();
        final DescriptiveUrl url = new DescriptiveUrl("http://example.net");
        list.add(url);
        assertEquals(DescriptiveUrl.EMPTY, list.find(DescriptiveUrl.Type.provider));
        assertEquals(url, list.find(DescriptiveUrl.Type.http));
    }

    @Test
    public void testFindCorresponding() {
        final DescriptiveUrlBag file = new DescriptiveUrlBag();
        final DescriptiveUrl fileProvider = new DescriptiveUrl("s3://b/f", DescriptiveUrl.Type.provider);
        final DescriptiveUrl fileHttp = new DescriptiveUrl("https://b/f", DescriptiveUrl.Type.http);
        final DescriptiveUrl fileSigned1 = new DescriptiveUrl("https://b/f?s=1", DescriptiveUrl.Type.signed, "1");
        final DescriptiveUrl fileSigned2 = new DescriptiveUrl("https://b/f?s=2", DescriptiveUrl.Type.signed, "2");
        file.add(fileProvider);
        file.add(fileHttp);
        file.add(fileSigned1);
        file.add(fileSigned2);
        final DescriptiveUrlBag directory = new DescriptiveUrlBag();
        final DescriptiveUrl directoryProvider = new DescriptiveUrl("s3://b/d/", DescriptiveUrl.Type.provider);
        final DescriptiveUrl directoryHttp = new DescriptiveUrl("https://b/d/", DescriptiveUrl.Type.http);
        directory.add(directoryProvider);
        directory.add(directoryHttp);
        assertEquals(directoryProvider, directory.find(file, fileProvider));
        assertEquals(directoryHttp, directory.find(file, fileHttp));
        assertEquals(DescriptiveUrl.EMPTY, directory.find(file, fileSigned1));
        assertEquals(DescriptiveUrl.EMPTY, directory.find(file, fileSigned2));
        assertEquals(fileHttp, file.find(directory, directoryHttp));
        final DescriptiveUrlBag other = new DescriptiveUrlBag();
        final DescriptiveUrl otherSigned1 = new DescriptiveUrl("https://b/o?s=1", DescriptiveUrl.Type.signed, "1");
        final DescriptiveUrl otherSigned2 = new DescriptiveUrl("https://b/o?s=2", DescriptiveUrl.Type.signed, "2");
        other.add(otherSigned1);
        other.add(otherSigned2);
        assertEquals(otherSigned1, other.find(file, fileSigned1));
        assertEquals(otherSigned2, other.find(file, fileSigned2));
        assertEquals(DescriptiveUrl.EMPTY, other.find(file, new DescriptiveUrl("https://unknown")));
    }
}
