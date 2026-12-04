package app.evadocs.android;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
public class DocumentFormatTest {
 @Test public void knownFilenameWinsWhenSourceClaimsGenericText() {
  assertEquals("docx",DocumentFormat.detect("Report.DOCX",null,"text/plain","application/octet-stream"));
 }
 @Test public void uriExtensionWorksWithoutProviderMetadata() {
  assertEquals("pdf",DocumentFormat.detect(null,"report.2026.PDF","application/octet-stream",null));
 }
 @Test public void intentTypeOpensAnOpaqueProviderUri() {
  assertEquals("xlsx",DocumentFormat.detect(null,"42","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","application/octet-stream"));
 }
 @Test public void specificProviderTypeAndMimeParametersAreSupported() {
  assertEquals("text",DocumentFormat.detect(null,"42","application/octet-stream"," Text/CSV; charset=utf-8 "));
 }
 @Test public void unsupportedFormatsAreNotDocuments() {
  assertEquals("",DocumentFormat.detect("a.odt","42","application/vnd.oasis.opendocument.text","application/octet-stream"));
  assertEquals("",DocumentFormat.detect(null,"42","application/octet-stream",null));
  assertEquals("legacy",DocumentFormat.detect("a.doc",null,"text/plain",null));
 }
}
