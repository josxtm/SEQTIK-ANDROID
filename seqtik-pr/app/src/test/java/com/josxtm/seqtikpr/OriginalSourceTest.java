package com.josxtm.seqtikpr;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Map;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class OriginalSourceTest {
    private final byte[] html="<html>fixture only</html>".getBytes(StandardCharsets.UTF_8);
    private final byte[] json="{}".getBytes(StandardCharsets.UTF_8);
    private final Map<String,String> hashes=Map.of("index.html",OriginalSource.sha(html),"coordination-events.json",OriginalSource.sha(json));
    private byte[] archive(Map<String,byte[]> files)throws IOException {
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(buffer)){
            for(Map.Entry<String,byte[]> e:files.entrySet()){
                zip.putNextEntry(new ZipEntry(e.getKey()));zip.write(e.getValue());zip.closeEntry();
            }
        }
        return buffer.toByteArray();
    }
    @Test public void exactBytesPreserved()throws IOException {
        byte[] zip=archive(Map.of("index.html",html,"coordination-events.json",json));
        Map<String,byte[]> found=OriginalSource.verifyExact(zip,OriginalSource.sha(zip),hashes);
        assertArrayEquals(html,found.get("index.html"));
        assertArrayEquals(json,found.get("coordination-events.json"));
    }
    @Test(expected=IOException.class) public void productionRejectsFixture()throws IOException {
        OriginalSource.verify(archive(Map.of("index.html",html,"coordination-events.json",json)));
    }
    @Test(expected=IOException.class) public void wrongArchiveDigest()throws IOException {
        OriginalSource.verifyExact(archive(Map.of("index.html",html,"coordination-events.json",json)),"bad",hashes);
    }
    @Test(expected=IOException.class) public void memberMismatch()throws IOException {
        byte[] zip=archive(Map.of("index.html",json,"coordination-events.json",json));
        OriginalSource.verifyExact(zip,OriginalSource.sha(zip),hashes);
    }
    @Test(expected=IOException.class) public void missingMember()throws IOException {
        byte[] zip=archive(Map.of("index.html",html));
        OriginalSource.verifyExact(zip,OriginalSource.sha(zip),hashes);
    }
    @Test(expected=IOException.class) public void rejectExtraPath()throws IOException {
        byte[] zip=archive(Map.of("index.html",html,"coordination-events.json",json,"../escape",json));
        OriginalSource.verifyExact(zip,OriginalSource.sha(zip),hashes);
    }
    @Test(expected=IOException.class) public void boundedRead()throws IOException {
        OriginalSource.readBounded(new ByteArrayInputStream(new byte[9]),8);
    }
}
