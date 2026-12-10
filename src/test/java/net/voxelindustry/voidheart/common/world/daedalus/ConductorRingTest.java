package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConductorRingTest
{
    @Test
    void theRingRunsTenBlocksASecondToTwelve()
    {
        assertEquals(0.5, ConductorRing.radius(1));
        assertEquals(10, ConductorRing.radius(20));
        assertEquals(ConductorRing.REACH, ConductorRing.radius(ConductorRing.RUN_TICKS));
        assertEquals(ConductorRing.REACH, ConductorRing.radius(ConductorRing.RUN_TICKS + 10));
        assertEquals(24, ConductorRing.RUN_TICKS);
    }

    @Test
    void eachBodyWithinReachIsReachedOnExactlyOneTick()
    {
        for (double distance = 0; distance <= ConductorRing.REACH + 0.25; distance += 0.05)
        {
            int ticks = 0;
            for (int tick = 1; tick <= ConductorRing.RUN_TICKS + 5; tick++)
            {
                if (ConductorRing.reaches(tick, distance, 0.3))
                    ticks++;
            }
            assertEquals(1, ticks, "A body " + distance + " blocks out");
        }
    }

    @Test
    void aBodyBeyondReachIsNeverReached()
    {
        for (int tick = 1; tick <= ConductorRing.RUN_TICKS + 5; tick++)
            assertFalse(ConductorRing.reaches(tick, ConductorRing.REACH + 1, 0.3), "Tick " + tick);
    }

    @Test
    void aBroadBodyIsReachedWhenTheRingMeetsItsSide()
    {
        // Its middle 4 blocks out, its side 3.3: reached at 3.5, the seventh tick, not the eighth
        assertTrue(ConductorRing.reaches(7, 4, 0.7));
        assertFalse(ConductorRing.reaches(8, 4, 0.7));
    }

    @Test
    void onlyFeetOnTheFloorAreStruck()
    {
        assertTrue(ConductorRing.onFloor(true, 64, 64));
        assertTrue(ConductorRing.onFloor(true, 64.0625, 64), "A carpet");
        assertFalse(ConductorRing.onFloor(true, 64.5, 64), "A stair or a slab");
        assertFalse(ConductorRing.onFloor(true, 65, 64), "A prop");
        assertFalse(ConductorRing.onFloor(false, 64, 64), "Jumping");
        assertFalse(ConductorRing.onFloor(true, 63, 64), "A step down");
    }

    @Test
    void itHoldsNoMoreThanThreeCharges()
    {
        assertEquals(1, ConductorRing.drink(0));
        assertEquals(3, ConductorRing.drink(2));
        assertEquals(3, ConductorRing.drink(3));
    }

    @Test
    void aBodySteppingInAcrossTheRingIsCaught()
    {
        // Its edge 3.1 out as the ring stands at 3, then 2.9 out as the ring runs on: it crossed the ring
        int tick = 1;
        while (ConductorRing.radius(tick) < 3)
            tick++;
        double radius = ConductorRing.radius(tick);
        assertTrue(ConductorRing.reaches(tick + 1, radius - 0.1 + 0.3, radius + 0.1 + 0.3, 0.3));
        assertFalse(ConductorRing.reaches(tick + 1, radius - 0.1 + 0.3, radius - 0.2 + 0.3, 0.3), "Already inside the ring last tick");
    }
}
