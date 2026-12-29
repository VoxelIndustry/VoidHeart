package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThuriferPatternTest
{
    /** How high a player's feet stand over the floor each tick of a vanilla jump, from its first. */
    private static double[] jump()
    {
        var feet = new double[13];
        double y = 0, velocity = 0.42;
        for (int tick = 0; tick < feet.length; tick++)
        {
            y = Math.max(0, y + velocity);
            velocity = (velocity - 0.08) * 0.98;
            feet[tick] = y;
        }
        return feet;
    }

    @Test
    void eachStepAddsARingAndQuickensTheBeat()
    {
        for (int step = 1; step < PilgrimRunes.STEPS; step++)
        {
            assertTrue(ThuriferPattern.rings(step) > ThuriferPattern.rings(step - 1));
            assertTrue(ThuriferPattern.beat(step) < ThuriferPattern.beat(step - 1));
        }
    }

    @Test
    void aPlayerCanLandAndJumpAgainBetweenRings()
    {
        var feet = jump();
        int airborne = 0;
        while (airborne < feet.length && feet[airborne] > 0)
            airborne++;
        int quickest = ThuriferPattern.beat(PilgrimRunes.STEPS - 1);
        assertTrue(quickest >= airborne + 1, "Rings " + quickest + " ticks apart should leave time to land from a " + airborne + "-tick jump and jump again");
    }

    @Test
    void aWellTimedJumpPassesOverARing()
    {
        var feet = jump();
        double distance = 6;
        // The ticks its band is over the place
        int from = -1, to = -1;
        for (int age = 1; age < 100; age++)
            if (ThuriferPattern.sweeps(age, distance))
            {
                if (from < 0)
                    from = age;
                to = age;
            }
        assertTrue(from > 0);
        boolean someStart = false;
        for (int start = from - feet.length; start <= from; start++)
        {
            boolean clear = true;
            for (int age = from; age <= to; age++)
            {
                int tick = age - start - 1;
                double above = tick >= 0 && tick < feet.length ? feet[tick] : 0;
                clear &= ThuriferPattern.clears(above);
            }
            someStart |= clear;
        }
        assertTrue(someStart, "Some moment to jump should carry a player over a ring");
        assertTrue(to - from + 1 <= 4, "A ring should pass a place in a few ticks, not " + (to - from + 1));
    }

    @Test
    void aRingSweepsEveryPlaceItPassesExactlyInARunOfTicks()
    {
        for (double distance = 0; distance < 40; distance += 0.37)
        {
            int runs = 0;
            boolean was = false;
            for (int age = 1; age < 200; age++)
            {
                boolean now = ThuriferPattern.sweeps(age, distance);
                if (now && !was)
                    runs++;
                was = now;
            }
            assertEquals(1, runs, "A ring should pass " + distance + " blocks out once");
        }
    }

    @Test
    void theCenserIsAtAnEndOfItsSwingAsEachRingGoesOut()
    {
        for (int step = 0; step < PilgrimRunes.STEPS; step++)
        {
            assertEquals(0, ThuriferPattern.swing(-ThuriferPattern.WIND, step), 1e-4, "It should start its swing from hanging still");
            for (int ring = 0; ring < ThuriferPattern.rings(step); ring++)
                assertEquals(ThuriferPattern.SWING, Math.abs(ThuriferPattern.swing(ThuriferPattern.sends(step, ring), step)), 1e-4);
            assertEquals(0, ThuriferPattern.swing(ThuriferPattern.last(step) + ThuriferPattern.WIND, step), 1e-4, "It should settle after its hymn");
        }
    }

    @Test
    void aPealComesNoQuickerThanItsQuickestHymn()
    {
        assertTrue(ThuriferPattern.PEAL_BEAT >= ThuriferPattern.beat(PilgrimRunes.STEPS - 1));
        // Its move is no hymn's, so it can't be taken for one
        assertEquals(-1, Thurifer.hymnStep(Thurifer.PEAL));
    }
}
