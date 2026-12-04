package app.evadocs.android;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class HistoryPanelTest {
    @Test public void longListStopsAtTwoThirds() {
        assertEquals(400,HistoryPanel.limit(600,85,950));
    }
    @Test public void shortListUsesItsContentHeight() {
        assertEquals(118,HistoryPanel.limit(600,85,118));
    }
    @Test public void compactScreenAlwaysReservesTheOpenButton() {
        assertEquals(135,HistoryPanel.limit(220,85,950));
        assertEquals(0,HistoryPanel.limit(80,85,950));
    }
}