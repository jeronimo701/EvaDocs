package app.evadocs.android;

import org.junit.Test;
import static org.junit.Assert.*;

public class PdfSwipeTest {
    @Test public void fitWidthTurnsInBothDirections() {
        int next=PdfSwipe.choose(-90,4,8,false,false,true,true),previous=PdfSwipe.choose(90,4,8,false,false,true,true);
        assertEquals(1,PdfSwipe.pageDelta(next));assertEquals(-1,PdfSwipe.pageDelta(previous));
        assertTrue(PdfSwipe.commit(next,-90,4,66));
        assertTrue(PdfSwipe.commit(previous,90,4,66));
    }
    @Test public void zoomedPagePansUntilGestureStartsAtRelevantEdge() {
        assertEquals(PdfSwipe.PAN,PdfSwipe.choose(-105,2,8,true,true,true,true));
        assertEquals(PdfSwipe.PAN,PdfSwipe.choose(105,2,8,true,true,true,true));
        assertEquals(PdfSwipe.NEXT,PdfSwipe.choose(-105,2,8,true,false,true,true));
        assertEquals(PdfSwipe.PREVIOUS,PdfSwipe.choose(105,2,8,false,true,true,true));
    }
    @Test public void verticalDiagonalTapAndReversedSwipesNeverTurn() {
        assertEquals(PdfSwipe.PAN,PdfSwipe.choose(-65,120,8,false,false,true,true));
        assertEquals(PdfSwipe.PAN,PdfSwipe.choose(60,59,8,false,false,true,true));
        assertEquals(PdfSwipe.WAIT,PdfSwipe.choose(2,4,8,false,false,true,true));
        assertFalse(PdfSwipe.commit(PdfSwipe.NEXT,-32,2,66));
        assertFalse(PdfSwipe.commit(PdfSwipe.NEXT,80,3,66));
    }
    @Test public void verticalTurnRequiresTheRelevantScrollEdge() {
        assertEquals(PdfSwipe.PAN,PdfSwipe.choose(2,-132,8,false,false,true,true));
        int next=PdfSwipe.choose(2,-132,8,false,false,true,false);
        int previous=PdfSwipe.choose(2,132,8,false,false,false,true);
        assertEquals(1,PdfSwipe.pageDelta(next));assertEquals(-1,PdfSwipe.pageDelta(previous));
        assertTrue(PdfSwipe.commit(next,2,-132,84));
        assertFalse(PdfSwipe.commit(previous,2,50,84));
    }
}
