package app.evadocs.android;

import org.junit.Test;
import static org.junit.Assert.*;

public class RasterZoomTest {
    @Test public void wideAndTallImagesAreCentredWithoutStretching() {
        RasterZoom wide=new RasterZoom(600,300);wide.viewport(300,600);
        assertEquals(.5f,wide.scale,.001f);assertEquals(0,wide.left,.001f);assertEquals(225,wide.top,.001f);
        RasterZoom tall=new RasterZoom(250,500);tall.viewport(600,300);
        assertEquals(.6f,tall.scale,.001f);assertEquals(225,tall.left,.001f);assertEquals(0,tall.top,.001f);
    }
    @Test public void pinchKeepsPointUnderFingerAndPanStopsAtImageEdges() {
        RasterZoom z=new RasterZoom(800,600);z.viewport(400,300);
        z.zoom(2,120,90,130,95);
        assertEquals(1,z.scale,.001f);
        assertEquals(130,z.left+240*z.scale,.001f);assertEquals(95,z.top+180*z.scale,.001f);
        z.pan(-10000,10000);
        assertEquals(-400,z.left,.001f);assertEquals(0,z.top,.001f);
    }
    @Test public void originalPixelSizeAndFitStayCentredAfterViewportResize() {
        RasterZoom z=new RasterZoom(40,20);z.viewport(400,300);
        assertEquals(10,z.scale,.001f);
        z.reset(true);assertEquals(1,z.scale,.001f);assertEquals(180,z.left,.001f);assertEquals(140,z.top,.001f);
        z.reset(false);z.viewport(300,400);
        assertEquals(7.5f,z.scale,.001f);assertEquals(125,z.top,.001f);
    }
}
