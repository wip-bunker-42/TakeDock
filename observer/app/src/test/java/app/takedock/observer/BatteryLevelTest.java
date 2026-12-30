package app.takedock.observer;

import org.junit.Test;
import static org.junit.Assert.*;

public class BatteryLevelTest {
    @Test public void preservesEmptyAndFullAndRoundsScaledLevels() {
        assertEquals(Integer.valueOf(0), BatteryLevel.percent(true, 0, 100));
        assertEquals(Integer.valueOf(100), BatteryLevel.percent(true, 255, 255));
        assertEquals(Integer.valueOf(67), BatteryLevel.percent(true, 2, 3));
    }

    @Test public void absentOrInvalidReadingsAreUnavailable() {
        assertNull(BatteryLevel.percent(false, 50, 100));
        assertNull(BatteryLevel.percent(true, -1, 100));
        assertNull(BatteryLevel.percent(true, 101, 100));
        assertNull(BatteryLevel.percent(true, 0, 0));
        assertNull(BatteryLevel.percent(true, 20, -1));
    }
}
