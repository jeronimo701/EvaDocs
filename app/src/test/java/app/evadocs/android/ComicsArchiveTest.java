package app.evadocs.android;

import java.io.*;
import java.nio.file.Files;
import java.util.zip.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ComicsArchiveTest {
    private static final byte[] PNG = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO0D0xkAAAAASUVORK5CYII=");
    private static void add(ZipOutputStream out,String name,byte[] value)throws IOException{
        out.putNextEntry(new ZipEntry(name));out.write(value);out.closeEntry();
    }
    @Test public void naturalOrderSafeNamesMagicAndRead() throws Exception {
        File f=Files.createTempFile("comic",".zip").toFile();
        try {
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){
                add(out,"Chapter/10.PNG",PNG);add(out,"Chapter/2.png",PNG);add(out,"Chapter/1.png",PNG);
                add(out,"Chapter/../0.png",PNG);add(out,"__MACOSX/page.png",PNG);
                add(out,"/4.png",PNG);add(out,"description.md",PNG);add(out,"bad.png",new byte[]{1,2,3});
            }
            ComicsArchive a=ComicsArchive.open(f,"cbr");
            try {
                assertEquals(4,a.count());
                int one=-1;
                for(int i=0;i<a.count();i++)if(a.name(i).equals("1.png"))one=i;
                assertTrue(one>=0 && one+2<a.count());
                assertEquals("2.png",a.name(one+1));
                assertEquals("10.PNG",a.name(one+2));
                assertArrayEquals(PNG,a.page(one));
                for(int i=0;i<a.count();i++)if(a.name(i).equals("bad.png")){
                    try{a.page(i);fail("spoofed page accepted");}catch(IOException expected){}
                }
            } finally { a.close(); }
            try{a.page(0);fail("closed archive readable");}catch(IOException expected){}
        } finally {f.delete();}
    }
    @Test public void rejectsArchiveWithNoImagePages()throws Exception{
        File f=Files.createTempFile("comic",".zip").toFile();
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){
                add(out,"readme.txt",new byte[]{1});add(out,"../image.png",PNG);
            }
            try{ComicsArchive.open(f,"zip");fail("archive without pages accepted");}catch(IOException expected){}
        }finally{f.delete();}
    }
    @Test public void oversizedUncompressedPageIsOmitted()throws Exception{
        File f=Files.createTempFile("comic",".zip").toFile();
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){
                out.putNextEntry(new ZipEntry("1.png"));
                byte[] buffer=new byte[16384];
                for(int i=0;i<=ComicsArchive.MAX_PAGE_BYTES/buffer.length;i++)out.write(buffer);
                out.closeEntry();add(out,"2.jpg",PNG);
            }
            try(ComicsArchive a=ComicsArchive.open(f,"cbz")){
                assertEquals(1,a.count());assertEquals("2.jpg",a.name(0));
            }
        }finally{f.delete();}
    }
    @Test public void opensActualRar5WithTwoRasterPages()throws Exception{
        // Two synthetic PNG pages stored by WinRAR using the RAR5 format.
        String b64="UmFyIRoHAQAzkrXlCgEFBgAFAQGAgADXdjPoIgIDC8QABMQAIB1JXV6AAAAGMTAucG5nCgMCcR+L1UKK3QGJUE5HDQoaCgAAAA1JSERSAAAAAQAAAAEIBAAAALUcDAIAAAALSURBVHjaY/z/HwADAwIA7QPTGQAAAABJRU5ErkJgghjmlaghAgMLxAAExAAgHUldXoAAAAUyLnBuZwoDApDvitVCit0BiVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO0D0xkAAAAASUVORK5CYIIdd1ZRAwUEAA==";
        File f=Files.createTempFile("comic",".cbr").toFile();
        try{
            Files.write(f.toPath(),java.util.Base64.getDecoder().decode(b64));
            try(ComicsArchive a=ComicsArchive.open(f,"cbr")){
                assertEquals(2,a.count());
                assertEquals("2.png",a.name(0));assertEquals("10.png",a.name(1));
                assertArrayEquals(PNG,a.page(0));assertArrayEquals(PNG,a.page(1));
            }
        }finally{f.delete();}
    }
}
