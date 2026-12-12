package app.evadocs.android;

import org.junit.Test;
import static org.junit.Assert.*;

public class PdfGeometryTest {
    @Test public void portraitFitsBothDimensionsAtBaseZoom() {
        PdfGeometry page=PdfGeometry.of(900,1000,600,900,PdfGeometry.FIT_PAGE,1);
        assertEquals(667,page.width);assertEquals(1000,page.height);
        PdfGeometry width=PdfGeometry.of(900,1000,600,900,PdfGeometry.FIT_WIDTH,1);
        assertEquals(900,width.width);assertEquals(1350,width.height);
    }
    @Test public void landscapeFitUsesAvailableWidthAndPreservesAspect() {
        PdfGeometry p=PdfGeometry.of(640,1200,1000,500,PdfGeometry.FIT_PAGE,1);
        assertEquals(640,p.width);assertEquals(320,p.height);
    }
    @Test public void highZoomCannotAllocateUnboundedBitmap() {
        PdfGeometry p=PdfGeometry.of(9000,12000,1000,1300,PdfGeometry.FIT_WIDTH,4);
        assertTrue(p.rasterWidth<p.width);
        assertTrue(p.rasterWidth<=4096 && p.rasterHeight<=4096);
        assertTrue((long)p.rasterWidth*p.rasterHeight<=8_000_000L);
        assertEquals((double)p.width/p.height,(double)p.rasterWidth/p.rasterHeight,0.004);
    }
}
