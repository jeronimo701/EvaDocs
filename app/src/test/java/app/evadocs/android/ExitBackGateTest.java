package app.evadocs.android;

import static org.junit.Assert.*;
import org.junit.Test;

public class ExitBackGateTest {
    @Test public void firstPromptsSecondWithinWindowExitsAndDisarms(){
        ExitBackGate gate=new ExitBackGate();
        assertFalse(gate.press(0));
        assertTrue(gate.press(ExitBackGate.WINDOW_MS));
        assertFalse(gate.press(ExitBackGate.WINDOW_MS+1));
    }
    @Test public void lateSecondBeginsANewWindow(){
        ExitBackGate gate=new ExitBackGate();
        assertFalse(gate.press(100));
        assertFalse(gate.press(100+ExitBackGate.WINDOW_MS+1));
        assertTrue(gate.press(100+ExitBackGate.WINDOW_MS+40));
    }
    @Test public void losingFocusOrNavigatingDisarms(){
        ExitBackGate gate=new ExitBackGate();
        assertFalse(gate.press(100));
        gate.reset();
        assertFalse(gate.press(101));
        assertTrue(gate.press(200));
    }
}
