package app.evadocs.android;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Read-only DOCX content, using package-internal relationships only. */
final class WordDocument {
    static final int MAX_IMAGE=10*1024*1024, MAX_ALL_IMAGES=24*1024*1024, MAX_PLACEMENTS=100;
    private static final String WORD_STRICT="http://purl.oclc.org/ooxml/wordprocessingml/main";
    private static final String REL="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String REL_STRICT="http://purl.oclc.org/ooxml/officeDocument/relationships";
    private static final String PACKAGE_REL="http://schemas.openxmlformats.org/package/2006/relationships";
    private static final String DRAW="http://schemas.openxmlformats.org/drawingml/2006/main";
    private static final String DRAW_STRICT="http://purl.oclc.org/ooxml/drawingml/main";
    private static final String VML="urn:schemas-microsoft-com:vml";
    private static final String MC="http://schemas.openxmlformats.org/markup-compatibility/2006";
    static final class Picture {
        final int offset;
        final String path;
        final byte[] data;
        Picture(int offset,String path,byte[] data){this.offset=offset;this.path=path;this.data=data;}
    }
    final String text;
    final List<Picture> pictures;
    private WordDocument(String text,List<Picture> pictures){this.text=text;this.pictures=Collections.unmodifiableList(pictures);}
    private static final class Ref {
        final int offset;final String path;
        Ref(int offset,String path){this.offset=offset;this.path=path;}
    }
    private static final class Alternate {
        boolean placed,seen;
    }
    private static boolean word(String ns){return Office.WORD.equals(ns)||WORD_STRICT.equals(ns);}
    private static String relId(Attributes a,String key){
        String id=a.getValue(REL,key);
        return id==null?a.getValue(REL_STRICT,key):id;
    }
    private static String internalImage(String t){
        if(t==null||t.length()>360)return null;
        String p=t.startsWith("/word/")?t.substring(1):"word/"+t;
        if(!p.startsWith("word/media/")||p.indexOf('\\')>=0||p.indexOf(':')>=0||p.indexOf('%')>=0||p.indexOf('?')>=0||p.indexOf('#')>=0)return null;
        for(String part:p.split("/",-1))
            if(part.isEmpty()||part.equals("..")||part.equals(".")||part.chars().anyMatch(c->c<32||c==127))return null;
        String lower=p.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png")||lower.endsWith(".jpg")||lower.endsWith(".jpeg")||lower.endsWith(".webp")?p:null;
    }
    static boolean raster(byte[] b){
        if(b==null)return false;
        return b.length>=24 && b[0]==(byte)0x89 && b[1]==80 && b[2]==78 && b[3]==71 && b[4]==13 && b[5]==10 && b[6]==26 && b[7]==10
            || b.length>4 && b[0]==(byte)0xff && b[1]==(byte)0xd8 && b[2]==(byte)0xff
            || b.length>=16 && b[0]==82 && b[1]==73 && b[2]==70 && b[3]==70 && b[8]==87 && b[9]==69 && b[10]==66 && b[11]==80;
    }
    static WordDocument read(File file,boolean loadImages)throws Exception{
        try(ZipFile zip=new ZipFile(file)){
            if(zip.size()>15000)throw new IOException("Too many entries in Word document");
            Map<String,String> relationships=new HashMap<>();
            byte[] rels=Office.entry(zip,"word/_rels/document.xml.rels");
            if(rels!=null)Office.parse(rels,new DefaultHandler(){
                @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
                    if(!PACKAGE_REL.equals(ns)||!n.equals("Relationship"))return;
                    String id=a.getValue("Id"),type=a.getValue("Type"),mode=a.getValue("TargetMode");
                    if(id==null||id.length()>160||type==null||!(type.equals(REL+"/image")||type.equals(REL_STRICT+"/image")))return;
                    if(relationships.size()>=5000)throw new SAXException("Too many image relationships");
                    String p=mode==null||mode.equalsIgnoreCase("Internal")?internalImage(a.getValue("Target")):null;
                    // Ambiguous relationship IDs are never trusted, even if the other target was internal.
                    if(relationships.containsKey(id))relationships.put(id,null);
                    else relationships.put(id,p);
                }
            });
            StringBuilder text=new StringBuilder();
            List<Ref> refs=new ArrayList<>();
            Office.parse(Office.entry(zip,"word/document.xml"),new DefaultHandler(){
                int deletion,cell,containers,graphicCount; boolean inText,limitMarker;
                final Deque<Alternate> alternate=new ArrayDeque<>();
                void place(String p)throws SAXException{
                    if(!loadImages)return;
                    if(refs.size()>=MAX_PLACEMENTS+1)return;
                    if(refs.size()==MAX_PLACEMENTS){p=null;limitMarker=true;}
                    if(text.length()>0 && text.charAt(text.length()-1)!='\n')Office.add(text,"\n");
                    refs.add(new Ref(text.length(),p));
                    Office.add(text,"\ufffc\n");
                }
                void image(String id)throws SAXException{
                    if(deletion>0||containers==0)return;
                    graphicCount++;
                    String p=id==null?null:relationships.get(id);
                    if(!alternate.isEmpty()){
                        Alternate a=alternate.peek();a.seen=true;
                        if(a.placed||p==null)return;
                        a.placed=true;
                    }
                    place(p);
                }
                @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
                    if(MC.equals(ns)&&n.equals("AlternateContent")){alternate.push(new Alternate());return;}
                    if((DRAW.equals(ns)||DRAW_STRICT.equals(ns)) && n.equals("blip")){image(relId(a,"embed"));return;}
                    if(VML.equals(ns)&&n.equals("imagedata")){image(relId(a,"id"));return;}
                    if(!word(ns))return;
                    switch(n){
                        case "del": deletion++; break;
                        case "drawing":case "pict":
                            if(containers++==0)graphicCount=0;
                            break;
                        case "tc":cell++; break;
                        case "t":inText=true; break;
                        case "tab": if(deletion==0)Office.add(text,"\t"); break;
                        case "br":case "cr": if(deletion==0)Office.add(text,"\n"); break;
                    }
                }
                @Override public void characters(char[] a,int start,int size)throws SAXException{
                    if(inText&&deletion==0)Office.add(text,new String(a,start,size));
                }
                @Override public void endElement(String ns,String n,String q)throws SAXException{
                    if(MC.equals(ns)&&n.equals("AlternateContent")&&!alternate.isEmpty()){
                        Alternate a=alternate.pop();
                        if(!alternate.isEmpty()){
                            alternate.peek().seen|=a.seen;
                            alternate.peek().placed|=a.placed;
                        }else if(a.seen&&!a.placed&&deletion==0)place(null);
                        return;
                    }
                    if(!word(ns))return;
                    switch(n){
                        case "del":deletion--;break;
                        case "drawing":case "pict":
                            if(--containers==0 && graphicCount==0 && deletion==0){
                                if(alternate.isEmpty())place(null);else alternate.peek().seen=true;
                            }
                            break;
                        case "t":inText=false;break;
                        case "p":if(deletion==0)Office.add(text,cell>0?" ":"\n\n");break;
                        case "tc":cell--;if(deletion==0)Office.add(text," │ ");break;
                        case "tr":
                            if(deletion==0){
                                if(text.length()>=3 && text.substring(text.length()-3).equals(" │ "))text.setLength(text.length()-3);
                                Office.add(text,"\n");
                            }
                            break;
                    }
                }
            });
            int start=0,end=text.length();
            while(start<end&&text.charAt(start)<=32)start++;
            while(end>start&&text.charAt(end-1)<=32)end--;
            List<Picture> images=new ArrayList<>();
            Map<String,byte[]> cache=new HashMap<>();
            int total=0;
            for(Ref ref:refs){
                byte[] bytes=null;
                if(ref.path!=null){
                    if(cache.containsKey(ref.path))bytes=cache.get(ref.path);
                    else {
                        ZipEntry e=zip.getEntry(ref.path);
                        int remaining=Math.min(MAX_IMAGE,MAX_ALL_IMAGES-total);
                        if(e!=null&&!e.isDirectory()&&remaining>0&&e.getSize()<=remaining){
                            try(InputStream input=zip.getInputStream(e)){
                                byte[] b=Office.bounded(input,remaining);
                                if(raster(b)){bytes=b;total+=b.length;}
                            }catch(InterruptedIOException interrupted){throw interrupted;}
                            catch(IOException badPicture){/* keep document text visible */}
                        }
                        cache.put(ref.path,bytes);
                    }
                }
                images.add(new Picture(ref.offset-start,ref.path,bytes));
            }
            return new WordDocument(text.substring(start,end),images);
        }
    }
}
