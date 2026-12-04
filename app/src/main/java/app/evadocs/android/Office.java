package app.evadocs.android;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

final class Office {
    static final int XML_MAX=6*1024*1024, TEXT_MAX=1024*1024, OUT_MAX=400000;
    static final String WORD="http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    static final String SHEET="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    static byte[] bounded(InputStream input,long limit)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[32768]; int n;
        while((n=input.read(b))>=0){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(out.size()+n>limit)throw new IOException("Файл слишком велик для лёгкого просмотрщика.");
            out.write(b,0,n);
        }
        return out.toByteArray();
    }
    static String decode(byte[] bytes)throws IOException {
        try{
            String text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
            return text.startsWith("\uFEFF")?text.substring(1):text;
        }catch(Exception e){throw new IOException("Поддерживается текст в UTF-8.",e);}
    }
    static byte[] entry(ZipFile z,String name)throws IOException{
        ZipEntry e=z.getEntry(name);
        if(e==null)return null;
        if(e.isDirectory()||e.getSize()>XML_MAX)throw new IOException("Раздел документа слишком велик.");
        try(InputStream in=z.getInputStream(e)){return bounded(in,XML_MAX);}
    }
    static void parse(byte[] bytes,DefaultHandler handler)throws Exception{
        if(bytes==null)throw new IOException("Документ повреждён или не поддерживается.");
        String text=decode(bytes);
        if(text.contains("<!DOCTYPE")||text.contains("<!ENTITY"))throw new IOException("Этот XML небезопасен для просмотра.");
        SAXParserFactory f=SAXParserFactory.newInstance(); f.setNamespaceAware(true);
        XMLReader r=f.newSAXParser().getXMLReader();
        for(String feature:new String[]{"http://xml.org/sax/features/external-general-entities","http://xml.org/sax/features/external-parameter-entities"}) {
            try{r.setFeature(feature,false);}catch(SAXException ignored){}
        }
        r.setEntityResolver((a,b)->{throw new SAXException("External entity not allowed");});
        r.setContentHandler(handler);
        r.parse(new InputSource(new StringReader(text)));
    }
    static void add(StringBuilder b,String s)throws SAXException{
        if(b.length()+s.length()>OUT_MAX)throw new SAXException("Документ слишком велик для текстового просмотра.");
        b.append(s);
    }
    static String docx(File f)throws Exception{
        try(ZipFile z=new ZipFile(f)){
            if(z.size()>15000)throw new IOException("Слишком много разделов документа.");
            StringBuilder b=new StringBuilder();
            parse(entry(z,"word/document.xml"),new DefaultHandler(){
                int cell=0, trackedDeletion=0, hidden=0; boolean text=false;
                @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
                    if(!WORD.equals(ns))return;
                    switch(n){
                        case "del":trackedDeletion++;break;
                        case "instrText":hidden++;break;
                        case "tc":cell++;break;
                        case "t":text=true;break;
                        case "tab": if(trackedDeletion==0)add(b,"\t");break;
                        case "br":case "cr":if(trackedDeletion==0)add(b,"\n");break;
                    }
                }
                @Override public void characters(char[] chars,int start,int size)throws SAXException{
                    if(text&&hidden==0&&trackedDeletion==0)add(b,new String(chars,start,size));
                }
                @Override public void endElement(String ns,String n,String q)throws SAXException{
                    if(!WORD.equals(ns))return;
                    switch(n){
                        case "del":trackedDeletion--;break;
                        case "instrText":hidden--;break;
                        case "t":text=false;break;
                        case "p":if(trackedDeletion==0)add(b,cell>0?" ":"\n\n");break;
                        case "tc":cell--;add(b," │ ");break;
                        case "tr":
                            if(b.length()>=3&&b.substring(b.length()-3).equals(" │ "))b.setLength(b.length()-3);
                            add(b,"\n");break;
                    }
                }
            });
            return b.toString().trim();
        }
    }
    interface Extra {String run() throws Exception;}
    static String xlsx(File f)throws Exception{
        try(ZipFile z=new ZipFile(f)){
            if(z.size()>15000)throw new IOException("Слишком много разделов таблицы.");
            List<String> strings=new ArrayList<>(); byte[] shared=entry(z,"xl/sharedStrings.xml");
            if(shared!=null)parse(shared,new DefaultHandler(){
                StringBuilder sb; boolean text;
                @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
                    if(!SHEET.equals(ns))return;
                    if(n.equals("si"))sb=new StringBuilder();
                    if(n.equals("t"))text=true;
                }
                @Override public void characters(char[] ch,int st,int len)throws SAXException{
                    if(text&&sb!=null)add(sb,new String(ch,st,len));
                }
                @Override public void endElement(String ns,String n,String q)throws SAXException{
                    if(!SHEET.equals(ns))return;
                    if(n.equals("t"))text=false;
                    if(n.equals("si")){if(strings.size()>=30000)throw new SAXException("Слишком много строк справочника.");strings.add(sb.toString());sb=null;}
                }
            });
            List<String> entries=new ArrayList<>();
            Enumeration<? extends ZipEntry> it=z.entries();
            while(it.hasMoreElements()){
                String n=it.nextElement().getName();
                if(n.matches("xl/worksheets/sheet[0-9]{1,6}\\.xml"))entries.add(n);
            }
            entries.sort(Comparator.comparingInt(n->Integer.parseInt(n.substring(19,n.length()-4))));
            if(entries.isEmpty())throw new IOException("Листы XLSX не найдены.");
            StringBuilder b=new StringBuilder();
            int sheet=0, parsedBytes=0;
            for(String n:entries){
                if(sheet>=12){add(b,"\nОстальные листы не показаны (лимит 12).\n");break;}
                byte[] payload=entry(z,n);
                parsedBytes+=payload.length;
                if(parsedBytes>XML_MAX*2){add(b,"\nОстальные листы слишком велики для предпросмотра.\n");break;}
                add(b, (sheet==0?"":"\n\n")+"Лист "+(++sheet)+"\n\n");
                parse(payload,new DefaultHandler(){
                    String type="",ref=""; StringBuilder value=new StringBuilder(); boolean text, formula;
                    int column, cells;
                    @Override public void startElement(String ns,String n,String q,Attributes a)throws SAXException{
                        if(!SHEET.equals(ns))return;
                        switch(n){
                         case "row":column=0;break;
                         case "c": if(++cells>24000)throw new SAXException("Слишком много ячеек."); type=a.getValue("t"); ref=a.getValue("r"); value=new StringBuilder(); formula=false; break;
                         case "f":formula=true;break;
                         case "v":case "t":text=true;break;
                        }
                    }
                    @Override public void characters(char[] a,int i,int k)throws SAXException{if(text)add(value,new String(a,i,k));}
                    @Override public void endElement(String ns,String n,String q)throws SAXException{
                        if(!SHEET.equals(ns))return;
                        if(n.equals("v")||n.equals("t"))text=false;
                        if(n.equals("c")){
                            String v=value.toString();
                            if("s".equals(type)){try{v=strings.get(Integer.parseInt(v));}catch(RuntimeException e){v="";}}
                            if(v.isEmpty()&&formula)v="[формула без сохранённого результата]";
                            int idx=0;
                            if(ref!=null)for(int i=0;i<ref.length()&&i<3;i++){char x=ref.charAt(i);if(x<'A'||x>'Z')break;idx=idx*26+x-'A'+1;}
                            idx=Math.max(column+1,idx);
                            int gap=Math.min(15,idx-column-1);
                            if(column>0)add(b," │ ");
                            for(int i=0;i<gap;i++)add(b," │ ");
                            add(b,v.replace('\n',' '));column=idx;
                        }
                        if(n.equals("row"))add(b,"\n");
                    }
                });
            }
            return b.toString().trim();
        }
    }
}
