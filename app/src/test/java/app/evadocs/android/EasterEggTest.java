package app.evadocs.android;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class EasterEggTest {
    @Test public void onlyThirdSixthAndNinthTapsTrigger() {
        EasterEgg egg=new EasterEgg(9,new Random(23),null);
        for(int n=1;n<=18;n++)assertEquals(n%3==0,egg.tap()>=0);
    }
    @Test public void eachCycleContainsEveryLineAndBoundariesNeverRepeat() {
        int size=24,last=-1;boolean nonSequential=false;
        EasterEgg egg=new EasterEgg(size,new Random(42),null);
        for(int c=0;c<20;c++){
            Set<Integer> cycle=new HashSet<>();
            for(int n=0;n<size;n++){
                int got=fullGroup(egg);
                assertTrue(cycle.add(got));
                assertNotEquals(last,got);
                nonSequential|=got!=n;last=got;
            }
            assertEquals(size,cycle.size());
        }
        assertTrue(nonSequential);
    }
    @Test public void resumesUnfinishedShuffleWithoutCarryingPartialTaps() {
        EasterEgg egg=new EasterEgg(7,new Random(9),null);
        Set<Integer> seen=new HashSet<>();
        for(int n=0;n<6;n++)assertTrue(seen.add(fullGroup(egg)));
        egg.tap();egg.tap();
        EasterEgg restored=new EasterEgg(7,new Random(5),egg.snapshot());
        assertEquals(-1,restored.tap());
        assertEquals(-1,restored.tap());
        int last=restored.tap();
        assertTrue(seen.add(last));
        assertNotEquals(last,fullGroup(restored));
    }
    @Test public void leavingAboutDiscardsUnfinishedGroup() {
        EasterEgg egg=new EasterEgg(2,new Random(0),"2:7:8:9");
        assertEquals(-1,egg.tap());egg.cancelProgress();
        assertTrue(fullGroup(egg)>=0);
    }
    private static int fullGroup(EasterEgg e){
        assertEquals(-1,e.tap());assertEquals(-1,e.tap());return e.tap();
    }
}
