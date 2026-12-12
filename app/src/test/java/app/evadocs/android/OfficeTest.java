package app.evadocs.android;
import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import static org.junit.Assert.*;
public class OfficeTest {
 private File zip(String[] names,String[] payloads)throws Exception{
  File f=File.createTempFile("evadocs-test-",".zip");
  try(ZipOutputStream o=new ZipOutputStream(new FileOutputStream(f))){
   for(int i=0;i<names.length;i++){
    o.putNextEntry(new ZipEntry(names[i]));o.write(payloads[i].getBytes(StandardCharsets.UTF_8));o.closeEntry();
   }
  }
  return f;
 }
 @Test public void paragraphsTablesAndDeletedContent()throws Exception{
  String x="<w:document xmlns:w='"+Office.WORD+"'><w:body><w:p><w:r><w:t>Hi &amp; you</w:t></w:r><w:del><w:r><w:t>DONT</w:t></w:r></w:del></w:p><w:tbl><w:tr><w:tc><w:p><w:r><w:t>A</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>B</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>";
  File f=zip(new String[]{"word/document.xml"},new String[]{x});
  try{String s=Office.docx(f);assertTrue(s.contains("Hi & you"));assertFalse(s.contains("DONT"));assertTrue(s.matches("(?s).*A\\s+\\u2502\\s+B.*"));}finally{f.delete();}
 }
 @Test public void refusesDoctypeAndDoesNotReadOtherArchiveEntries()throws Exception{
  File f=zip(new String[]{"word/document.xml","word/media/foo.xml"},new String[]{"<!DOCTYPE w:document [<!ENTITY xx SYSTEM 'file:///private'>]><w:document xmlns:w='"+Office.WORD+"'>&xx;</w:document>","random"});
  try{assertThrows(IOException.class,()->Office.docx(f));}finally{f.delete();}
 }
 @Test public void tableValuesWithoutFormulaExecution()throws Exception{
  String shared="<sst xmlns='"+Office.SHEET+"'><si><t>Alpha</t></si></sst>";
  String sheet="<worksheet xmlns='"+Office.SHEET+"'><sheetData><row><c r='A1' t='s'><v>0</v></c><c r='C1'><f>1234+1</f><v>15</v></c></row></sheetData></worksheet>";
  File f=zip(new String[]{"xl/sharedStrings.xml","xl/worksheets/sheet1.xml"},new String[]{shared,sheet});
  try{String s=Office.xlsx(f);assertTrue(s.contains("Alpha"));assertTrue(s.contains("15"));assertFalse(s.contains("1234"));}finally{f.delete();}
 }
 @Test public void validatesUtf8AndReadLimit()throws Exception{
  assertEquals("Test",Office.decode(new byte[]{(byte)239,(byte)187,(byte)191,84,101,115,116}));
  assertThrows(IOException.class,()->Office.decode(new byte[]{(byte)0xff}));
  assertThrows(IOException.class,()->Office.bounded(new ByteArrayInputStream(new byte[64]),63));
 }
}