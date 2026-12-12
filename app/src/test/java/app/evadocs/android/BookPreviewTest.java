package app.evadocs.android;

import java.io.*;
import java.nio.charset.*;
import java.util.zip.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BookPreviewTest {
    private byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    private static void put(ZipOutputStream z,String n,String s)throws IOException{
        z.putNextEntry(new ZipEntry(n));
        z.write(s.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
    @Test public void epubReadsSpineOrderAndIgnoresActiveContent()throws Exception{
        File f=File.createTempFile("eva-epub-", ".epub");
        try{
            try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
                put(z,"mimetype","application/epub+zip");
                put(z,"META-INF/container.xml","<container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile media-type='application/oebps-package+xml' full-path='OPS/book.opf'/></rootfiles></container>");
                put(z,"OPS/book.opf","<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='a' href='chapters/ch%201.xhtml' media-type='application/xhtml+xml'/><item id='b' href='chapters/ch2.xhtml' media-type='application/xhtml+xml'/><item id='x' href='notes.xhtml' media-type='application/xhtml+xml'/></manifest><spine><itemref idref='b'/><itemref idref='x' linear='no'/><itemref idref='a'/></spine></package>");
                put(z,"OPS/chapters/ch 1.xhtml","<html xmlns='http://www.w3.org/1999/xhtml'><head><title>Hidden Metadata</title></head><body><p>Second paragraph.</p><p>Consecutive <em>word</em> here.<br/>New line.</p></body></html>");
                put(z,"OPS/chapters/ch2.xhtml","<!DOCTYPE html SYSTEM 'https://example.invalid/no-load.dtd'><html><head><title>Hidden Metadata</title></head><body><h1>First chapter</h1><p>Обычный текст.</p><script>Never show</script></body></html>");
            }
            assertEquals("First chapter\n\nОбычный текст.\n\nSecond paragraph.\n\nConsecutive word here.\nNew line.",BookPreview.epub(f));
        }finally{f.delete();}
    }
    @Test public void fb2ReadsLegacyEncodingAndParagraphsWithoutMetadata()throws Exception{
        String xml="<?xml version='1.0' encoding='windows-1251'?><FictionBook xmlns='http://www.gribuser.ru/xml/fictionbook/2.0'><description><title-info><book-title>Не показывать</book-title></title-info></description><body><section><title><p>Глава первая</p></title><p>Текст <strong>главы</strong>.</p><poem><stanza><v>Строка один</v><v>Строка два</v></stanza></poem></section></body><binary id='image'>metadata</binary></FictionBook>";
        byte[] data=xml.getBytes(Charset.forName("windows-1251"));
        assertEquals("Глава первая\n\nТекст главы.\n\nСтрока один\nСтрока два",BookPreview.fb2(new ByteArrayInputStream(data)));
    }
    @Test public void utf16AndNonBreakingWordSeparatorsReflow()throws Exception{
        String document="<?xml version='1.0' encoding='UTF-16'?><FictionBook><body><p>один\u00a0два\u202fтри\u2007четыре</p></body></FictionBook>";
        assertEquals("один два три четыре",BookPreview.fb2(new ByteArrayInputStream(document.getBytes(StandardCharsets.UTF_16))));
    }
    @Test public void externalOrEscapingPathsAreRejected()throws Exception{
        assertEquals("Text/cap 2.xhtml",BookPreview.internalPath("OPS/","../Text/cap%202.xhtml#title"));
        for(String href:new String[]{"https://example.invalid/host","//remote.test/file","/a/b","../../x","%2e%2e/%2e%2e/x","a%5Cb","../a%3Ab"}) {
            try{BookPreview.internalPath("OPS/",href);fail(href);}catch(IOException required){}
        }
    }
    @Test public void entityDeclarationsAreRejected()throws Exception{
        String x="<!DOCTYPE FictionBook [<!ENTITY remote SYSTEM 'file:///tmp/private'>]><FictionBook><body><p>&remote;</p></body></FictionBook>";
        try{BookPreview.fb2(new ByteArrayInputStream(bytes(x)));fail();}catch(IOException expected){}
    }
    @Test public void truncationExplicitAndDoesNotSplitSurrogate()throws Exception{
        String text="x".repeat(399_999)+"🙂plus";
        String r=BookPreview.fb2(new ByteArrayInputStream(bytes("<FictionBook><body><p>"+text+"</p></body></FictionBook>")));
        assertTrue(r.startsWith("x".repeat(399_999)+"\n\n[…"));
        assertFalse(r.chars().anyMatch(c->c>=0xd800&&c<=0xdfff));
    }
}
