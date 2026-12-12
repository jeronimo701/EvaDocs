package app.evadocs.android;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import static org.junit.Assert.*;

public class WordDocumentTest {
    @Rule public TemporaryFolder dir=new TemporaryFolder();
    private static final String REL="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String XML="<w:document xmlns:w='"+Office.WORD+"' xmlns:r='"+REL+"' xmlns:a='http://schemas.openxmlformats.org/drawingml/2006/main' xmlns:wp='http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing' xmlns:v='urn:schemas-microsoft-com:vml' xmlns:mc='http://schemas.openxmlformats.org/markup-compatibility/2006'><w:body>";
    private static final String END="</w:body></w:document>";
    private static final String START_REL="<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'>";
    private static void pngChunk(DataOutputStream out,String type,byte[] data)throws IOException{
        byte[] tag=utf8(type);
        CRC32 crc=new CRC32();crc.update(tag);crc.update(data);
        out.writeInt(data.length);out.write(tag);out.write(data);out.writeInt((int)crc.getValue());
    }
    private byte[] barcode()throws IOException{
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        DataOutputStream png=new DataOutputStream(result);
        png.write(new byte[]{(byte)0x89,80,78,71,13,10,26,10});
        ByteArrayOutputStream info=new ByteArrayOutputStream();
        DataOutputStream header=new DataOutputStream(info);
        header.writeInt(45);header.writeInt(7);
        header.write(new byte[]{8,0,0,0,0}); // 8-bit grayscale, no interlace.
        pngChunk(png,"IHDR",info.toByteArray());
        ByteArrayOutputStream pixels=new ByteArrayOutputStream();
        try(DeflaterOutputStream z=new DeflaterOutputStream(pixels)){
            for(int y=0;y<7;y++){z.write(0);for(int x=0;x<45;x++)z.write(x>=5&&x<=39&&x%2==1?0:255);}
        }
        pngChunk(png,"IDAT",pixels.toByteArray());pngChunk(png,"IEND",new byte[0]);
        return result.toByteArray();
    }
    private static byte[] rasterJpeg(){
        return java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAAAP/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AL+AD//Z");
    }
    private static void put(ZipOutputStream z,String n,byte[] bytes)throws IOException{
        z.putNextEntry(new ZipEntry(n));z.write(bytes);z.closeEntry();
    }
    private static byte[] utf8(String t){return t.getBytes(StandardCharsets.UTF_8);}
    private static String rel(String id,String target,String extras){
        return "<Relationship Type='"+REL+"/image' Id='"+id+"' Target='"+target+"' "+extras+"/>";
    }
    private static String drawing(String kind,String id){
        return "<w:drawing><wp:"+kind+"><a:blip r:embed='"+id+"'/></wp:"+kind+"></w:drawing>";
    }
    private File fixture(String body,String rels,byte[] png)throws IOException{
        File f=dir.newFile("fixture.docx");
        try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(f))){
            put(zip,"word/document.xml",utf8(XML+body+END));
            put(zip,"word/_rels/document.xml.rels",utf8(START_REL+rels+"</Relationships>"));
            put(zip,"word/media/bars.png",png);
            put(zip,"word/media/img.jpg",rasterJpeg());
            put(zip,"private.png",png);
        }
        return f;
    }
    @Test public void inlineAndAnchoredPicturesFollowTheirParagraphPosition()throws Exception{
        byte[] expected=barcode();
        File f=fixture("<w:p><w:r><w:t>Before</w:t>"+drawing("inline","bars")+"<w:t>After</w:t></w:r></w:p>"
            +"<w:p><w:r>"+drawing("anchor","jpg")+"<w:t>Next</w:t></w:r></w:p>",
            rel("bars","media/bars.png","")+rel("jpg","/word/media/img.jpg",""),expected);
        WordDocument doc=WordDocument.read(f,true);
        assertEquals(2,doc.pictures.size());
        int a=doc.pictures.get(0).offset,b=doc.pictures.get(1).offset;
        assertTrue(doc.text.indexOf("Before")<a && a<doc.text.indexOf("After"));
        assertTrue(doc.text.indexOf("After")<b && b<doc.text.indexOf("Next"));
        assertEquals('\ufffc',doc.text.charAt(a));assertEquals('\ufffc',doc.text.charAt(b));
        assertArrayEquals(expected,doc.pictures.get(0).data);
        byte[] png=doc.pictures.get(0).data;
        DataInputStream chunks=new DataInputStream(new ByteArrayInputStream(png,33,png.length-33));
        int length=chunks.readInt();assertEquals(0x49444154,chunks.readInt()); // IDAT
        byte[] compressed=new byte[length];chunks.readFully(compressed);
        byte[] pixels=Office.bounded(new InflaterInputStream(new ByteArrayInputStream(compressed)),7*46);
        assertEquals(0,pixels[3*46+1+5]&255);assertEquals(255,pixels[3*46+1+6]&255);
        assertTrue(WordDocument.raster(doc.pictures.get(1).data));
    }
    @Test public void externalTraversalVectorAndForeignTypeStayUnavailable()throws Exception{
        byte[] bars=barcode();
        String text="<w:p><w:r>"+drawing("inline","external")+drawing("inline","traversal")+drawing("inline","vector")+drawing("inline","mislabeled")+"</w:r></w:p>";
        String rels=rel("external","media/bars.png","TargetMode='External'")+rel("traversal","media/../../private.png","")
            +rel("vector","media/image.emf","")+rel("mislabeled","media/invalid.png","");
        WordDocument d=WordDocument.read(fixture(text,rels,bars),true);
        assertEquals(4,d.pictures.size());
        for(WordDocument.Picture p:d.pictures)assertNull(p.data);
    }
    @Test public void vmlFallbackIsUsedOnceWhenModernDrawingUnsupported()throws Exception{
        String body="<w:p><w:r><mc:AlternateContent><mc:Choice Requires='a'>"+drawing("inline","vector")+
            "</mc:Choice><mc:Fallback><w:pict><v:imagedata r:id='raster'/></w:pict></mc:Fallback></mc:AlternateContent>"+
            "</w:r></w:p>";
        byte[] bars=barcode();
        WordDocument doc=WordDocument.read(fixture(body,rel("vector","media/shape.emf","")+rel("raster","media/bars.png",""),bars),true);
        assertEquals(1,doc.pictures.size());assertArrayEquals(bars,doc.pictures.get(0).data);
    }
}
