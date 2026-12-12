package app.evadocs.android;

import java.io.*;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Bounded, offline textual preview of reflowable books; never executes book content. */
final class BookPreview {
    private static final int XML_LIMIT=12*1024*1024, META_LIMIT=2*1024*1024;
    private static final long EPUB_TOTAL=48L*1024*1024;
    private static final int TEXT_LIMIT=400_000, ITEM_LIMIT=12_000;
    private static final String CUT="\n\n[… оглавление и текст показаны не полностью: достигнут предел предпросмотра]";
    private static final Pattern ENCODING=Pattern.compile("^\\s*<\\?xml\\s+[^?]{0,180}encoding\\s*=\\s*(['\"])([A-Za-z0-9._-]+)\\1",Pattern.CASE_INSENSITIVE);
    private static final Pattern DTD=Pattern.compile("<!DOCTYPE\\s+[^\\[\\]<>]*>",Pattern.CASE_INSENSITIVE);
    private static final Pattern DECLARATION=Pattern.compile("<!\\s*(DOCTYPE|ENTITY)\\b",Pattern.CASE_INSENSITIVE);
    private static final Set<String> EPUB_BLOCK=set("p","div","section","article","aside","header","footer","blockquote","li","dt","dd","tr","figcaption","caption");
    private static final Set<String> EPUB_SKIP=set("head","script","style","noscript","iframe","object","embed","svg","canvas","audio","video","template");
    private static final Set<String> FB2_BLOCK=set("p","subtitle","v","text-author","epigraph","cite","poem","stanza","section","annotation","title");

    private static Set<String> set(String... values){return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));}

    private BookPreview() {}

    static String epub(File file)throws Exception {
        try(ZipFile zip=new ZipFile(file)) {
            if(zip.size()>ITEM_LIMIT)throw new IOException("Слишком много файлов внутри EPUB.");
            Rootfile root=new Rootfile();
            parse(entry(zip,"META-INF/container.xml",META_LIMIT),root);
            if(root.path==null)throw new IOException("В EPUB не найдено описание книги.");
            String opf=internalPath("",root.path);
            PackageFile pkg=new PackageFile();
            parse(entry(zip,opf,META_LIMIT),pkg);
            if(pkg.spine.isEmpty())throw new IOException("В EPUB не найден порядок глав.");
            Flow out=new Flow();
            String base=opf.contains("/")?opf.substring(0,opf.lastIndexOf('/')+1):"";
            long total=0;
            int count=0;
            for(String id:pkg.spine) {
                checkInterrupted();
                Item item=pkg.items.get(id);
                if(item==null)throw new IOException("В EPUB не найден файл главы.");
                if(!item.media.equals("application/xhtml+xml")&&!item.media.equals("text/html"))continue;
                String path=internalPath(base,item.href);
                byte[] chapter=entry(zip,path,XML_LIMIT);
                total+=chapter.length;
                if(total>EPUB_TOTAL) {out.cut=true;break;}
                out.newline(2);
                parse(chapter,new BookHandler(out,false));
                if(out.cut)break;
                count++;
            }
            if(count==0)throw new IOException("В EPUB нет поддерживаемых текстовых глав.");
            return out.result();
        }
    }

    static String fb2(InputStream input)throws Exception {
        Flow out=new Flow();
        BookHandler handler=new BookHandler(out,true);
        parse(Office.bounded(input,XML_LIMIT),handler);
        if(!handler.rootSeen)throw new IOException("Файл не похож на книгу FB2.");
        return out.result();
    }

    private static byte[] entry(ZipFile zip,String path,int max)throws IOException {
        ZipEntry e=zip.getEntry(path);
        if(e==null||e.isDirectory())throw new IOException("В EPUB отсутствует обязательный файл.");
        if(e.getSize()>max)throw new IOException("Глава EPUB слишком велика для предпросмотра.");
        try(InputStream in=zip.getInputStream(e)){return Office.bounded(in,max);}
    }

    static String internalPath(String base,String href)throws IOException {
        if(href==null||href.isEmpty()||href.length()>4096)throw new IOException("Недопустимая ссылка внутри EPUB.");
        try {
            URI u=new URI(href.replace(" ","%20"));
            String path=u.getPath();
            if(u.isAbsolute()||u.getRawAuthority()!=null||path==null||path.isEmpty()||
                path.startsWith("/")||path.indexOf('\\')>=0||path.indexOf(':')>=0||
                path.chars().anyMatch(c->c<32||c==127))
                throw new IOException("Внешняя ссылка непригодна для главы EPUB.");
            Deque<String> parts=new ArrayDeque<>();
            for(String p:(base+path).split("/",-1)) {
                if(p.equals(".")||p.isEmpty())continue;
                if(p.equals("..")) {
                    if(parts.isEmpty())throw new IOException("Недопустимый путь главы EPUB.");
                    parts.removeLast();
                } else parts.addLast(p);
            }
            if(parts.isEmpty())throw new IOException("Пустой путь главы EPUB.");
            return String.join("/",parts);
        } catch(java.net.URISyntaxException e) {throw new IOException("Невозможно прочитать путь главы EPUB.",e);}
    }

    private static String xmlText(byte[] b)throws IOException {
        Charset c=StandardCharsets.UTF_8;
        if(b.length>=2&&(b[0]==(byte)0xff&&b[1]==(byte)0xfe || b[0]==(byte)0xfe&&b[1]==(byte)0xff))c=StandardCharsets.UTF_16;
        else if(b.length>=4&&b[0]==0&&b[1]=='<'&&b[2]==0)c=StandardCharsets.UTF_16BE;
        else if(b.length>=4&&b[0]=='<'&&b[1]==0&&b[3]==0)c=StandardCharsets.UTF_16LE;
        else {
            String prefix=new String(b,0,Math.min(256,b.length),StandardCharsets.ISO_8859_1);
            if(prefix.startsWith("\u00ef\u00bb\u00bf"))prefix=prefix.substring(3);
            Matcher enc=ENCODING.matcher(prefix);
            if(enc.find())try{c=Charset.forName(enc.group(2));}catch(IllegalArgumentException e){throw new IOException("Неизвестная кодировка книги.",e);}
        }
        String s=c.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();
        if(!s.isEmpty()&&s.charAt(0)=='\ufeff')s=s.substring(1);
        // Remove simple public/system DTD declarations without ever resolving them.
        Matcher dtd=DTD.matcher(s);
        if(dtd.find())s=dtd.replaceFirst("");
        if(DECLARATION.matcher(s).find())throw new IOException("Небезопасная XML-разметка книги.");
        return s;
    }

    private static void parse(byte[] bytes,DefaultHandler handler)throws Exception{
        checkInterrupted();
        SAXParserFactory f=SAXParserFactory.newInstance();f.setNamespaceAware(true);
        XMLReader r=f.newSAXParser().getXMLReader();
        for(String feature:new String[]{"http://xml.org/sax/features/external-general-entities",
            "http://xml.org/sax/features/external-parameter-entities","http://apache.org/xml/features/nonvalidating/load-external-dtd"})
            try{r.setFeature(feature,false);}catch(SAXException ignored){}
        r.setEntityResolver((a,b)->{throw new SAXException("External entity not allowed");});
        r.setErrorHandler(handler);r.setContentHandler(handler);
        r.parse(new InputSource(new StringReader(xmlText(bytes))));
    }

    private static void checkInterrupted()throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }

    private static String local(String n,String q) {
        String s=n==null||n.isEmpty()?q:n;
        if(s==null)return "";
        int colon=s.lastIndexOf(':');
        return s.substring(colon+1).toLowerCase(Locale.ROOT);
    }

    private static final class Rootfile extends DefaultHandler {
        String path; boolean preferred;
        @Override public void startElement(String ns,String n,String q,Attributes a) {
            if(preferred||!local(n,q).equals("rootfile"))return;
            String p=a.getValue("full-path");
            if(p==null||p.isEmpty())return;
            if("application/oebps-package+xml".equals(a.getValue("media-type"))) {path=p;preferred=true;}
            else if(path==null)path=p;
        }
    }

    private static final class Item {
        final String href,media;
        Item(String href,String media){this.href=href;this.media=media;}
    }

    private static final class PackageFile extends DefaultHandler {
        final Map<String,Item> items=new HashMap<>();
        final List<String> spine=new ArrayList<>();
        int manifestDepth,spineDepth;
        @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
            switch(local(n,q)) {
                case "manifest":manifestDepth++;break;
                case "spine":spineDepth++;break;
                case "item":
                    if(manifestDepth==0)break;
                    String id=a.getValue("id"),href=a.getValue("href"),media=a.getValue("media-type");
                    if(id==null||href==null||media==null)break;
                    if(items.size()>=ITEM_LIMIT||items.putIfAbsent(id,new Item(href,media.trim().toLowerCase(Locale.ROOT)))!=null)
                        throw new SAXException("Invalid book manifest");
                    break;
                case "itemref":
                    if(spineDepth==0)break;
                    String ref=a.getValue("idref");
                    if(ref==null)break;
                    if(spine.size()>=ITEM_LIMIT)throw new SAXException("Too many book sections");
                    if(!"no".equalsIgnoreCase(a.getValue("linear")))spine.add(ref);
                    break;
            }
        }
        @Override public void endElement(String ns,String n,String q) {
            switch(local(n,q)){case "manifest":manifestDepth--;break;case "spine":spineDepth--;break;}
        }
    }

    private static final class Flow {
        final StringBuilder b=new StringBuilder();
        boolean pendingSpace,cut;
        void add(char c) {
            if(b.length()<TEXT_LIMIT)b.append(c);else cut=true;
        }
        void spaceText(char[] buf,int start,int len) {
            for(int i=start;!cut&&i<start+len;i++) {
                char c=buf[i];
                if(Character.isWhitespace(c)||c=='\u00a0'||c=='\u202f'||c=='\u2007')pendingSpace=true;
                else {
                    if(pendingSpace&&b.length()!=0&&b.charAt(b.length()-1)!='\n')add(' ');
                    pendingSpace=false;add(c);
                }
            }
        }
        void text(String value) {char[] a=value.toCharArray();spaceText(a,0,a.length);}
        void newline(int n) {
            pendingSpace=false;
            if(b.length()==0)return;
            int exists=0;
            for(int i=b.length()-1;i>=0&&b.charAt(i)=='\n';i--)exists++;
            while(exists++<n)add('\n');
        }
        String result()throws IOException {
            String s=b.toString().trim();
            if(!s.isEmpty()&&Character.isHighSurrogate(s.charAt(s.length()-1)))s=s.substring(0,s.length()-1);
            if(s.isEmpty())throw new IOException("Текст книги не найден.");
            return s+(cut?CUT:"");
        }
    }

    private static final class BookHandler extends DefaultHandler {
        final Flow out;
        final boolean fb2;
        int depth,body,skipped,pre;
        boolean rootSeen;
        BookHandler(Flow out,boolean fb2){this.out=out;this.fb2=fb2;}
        private boolean blocks(String tag){
            return fb2?FB2_BLOCK.contains(tag):EPUB_BLOCK.contains(tag) || tag.length()==2&&tag.charAt(0)=='h'&&tag.charAt(1)>='1'&&tag.charAt(1)<='6';
        }
        @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException {
            if(++depth>256)throw new SAXException("Book nesting limit");
            if(Thread.currentThread().isInterrupted())throw new SAXException(new InterruptedIOException());
            String tag=local(n,q);
            if(fb2&&depth==1)rootSeen=tag.equals("fictionbook");
            if(skipped>0){skipped++;return;}
            if(tag.equals("body")){if(body++==0)out.newline(2);return;}
            if(body==0)return;
            if(!fb2&&EPUB_SKIP.contains(tag)){skipped=1;return;}
            if(blocks(tag))out.newline(tag.equals("li")||tag.equals("v")||tag.equals("tr")?1:2);
            if(tag.equals("br")||tag.equals("empty-line"))out.newline(1);
            if(tag.equals("pre")){pre++;out.newline(2);}
            if(tag.equals("li"))out.text("• ");
            if(!fb2&&tag.equals("img")&&a.getValue("alt")!=null)out.text(a.getValue("alt"));
        }
        @Override public void endElement(String ns,String n,String q){
            depth--;
            if(skipped>0){skipped--;return;}
            String tag=local(n,q);
            if(body==0)return;
            if(tag.equals("body")){body--;out.newline(2);return;}
            if(tag.equals("pre")){pre--;out.newline(2);}
            if(tag.equals("td")||tag.equals("th"))out.text("  ");
            if(blocks(tag))out.newline(tag.equals("li")||tag.equals("v")||tag.equals("tr")?1:2);
        }
        @Override public void characters(char[] a,int start,int len) {
            if(body<=0||skipped>0||out.cut)return;
            if(pre>0)for(int i=start;i<start+len&&!out.cut;i++)out.add(a[i]);
            else out.spaceText(a,start,len);
        }
    }
}
