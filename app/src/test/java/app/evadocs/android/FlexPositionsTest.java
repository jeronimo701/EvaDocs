package app.evadocs.android;

import org.junit.Test;
import static org.junit.Assert.*;

public class FlexPositionsTest {
    @Test public void placementTracksAspectChanges() {
        float from=FlexPositions.normal(90,180);
        assertEquals(0.5f,from,0.001f);
        assertEquals(200,FlexPositions.position(from,400));
        assertEquals(0,FlexPositions.position(from,-1));
    }
    @Test public void clampHandlesSavedBounds() {
        assertEquals(180,FlexPositions.position(2f,180));
        assertEquals(0,FlexPositions.position(-2f,180));
        assertEquals(0,FlexPositions.position(Float.NaN,180));
    }
    @Test public void edgesMayTouchButControlsCannotOverlap() {
        assertFalse(FlexPositions.overlap(0,0,48,48,48,0,48,48));
        assertTrue(FlexPositions.overlap(0,0,48,48,47,47,48,48));
        assertFalse(FlexPositions.overlap(0,0,48,48,12,49,48,48));
    }
}
