package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantForms.Form;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class GisantFormsTest
{
    private static final double TALL = 1.8, GIRTH = 0.3;

    private static int cuts(Form form, int side, double ahead, double aside, double feet)
    {
        int cuts = 0;
        for (int tick = 0; tick <= form.ticks(); tick++)
        {
            if (GisantForms.cuts(form, side, tick, ahead, aside, feet, feet + TALL, GIRTH))
                cuts++;
        }
        return cuts;
    }

    private static int firstCut(Form form, int side, double ahead, double aside)
    {
        for (int tick = 0; tick <= form.ticks(); tick++)
        {
            if (GisantForms.cuts(form, side, tick, ahead, aside, 0, TALL, GIRTH))
                return tick;
        }
        return -1;
    }

    @Test
    void aSweepCutsWhoeverStandsInItsWayAndPassesUnderWhoeverJumps()
    {
        for (int side = -1; side <= 1; side += 2)
        {
            for (double round = -90; round <= 90; round += 15)
            {
                for (double far = 2.5; far <= REACH; far += 1)
                {
                    double ahead = Math.cos(Math.toRadians(round)) * far, aside = Math.sin(Math.toRadians(round)) * far;
                    assertTrue(cuts(Form.SWEEP, side, ahead, aside, 0) > 0, "missed at " + round + " " + far);
                    assertEquals(0, cuts(Form.SWEEP, side, ahead, aside, 1.1), "cut over the blade at " + round + " " + far);
                }
            }
            assertEquals(0, cuts(Form.SWEEP, side, 1, 0, 0), "cut at its own feet");
            assertEquals(0, cuts(Form.SWEEP, side, REACH + 1, 0, 0), "cut out of its reach");
            assertEquals(0, cuts(Form.SWEEP, side, -5, 0, 0), "cut behind it");
        }
    }

    /** How long a jump is over the blade is longer than the blade takes to pass. */
    @Test
    void oneJumpClearsASweep()
    {
        int[] over = new int[2];
        double height = 0, speed = 0.42;
        for (int tick = 1; height >= 0; tick++)
        {
            height += speed;
            speed = (speed - 0.08) * 0.98;
            if (height > SWEEP_HIGH)
            {
                over[0] = over[0] == 0 ? tick : over[0];
                over[1] = tick;
            }
        }
        int passing = 0;
        for (int tick = 0; tick <= Form.SWEEP.ticks(); tick++)
            passing += GisantForms.cuts(Form.SWEEP, 1, tick, STATION, 0, 0, TALL, GIRTH) ? 1 : 0;
        assertTrue(over[1] - over[0] + 1 >= passing + 2, "over it " + (over[1] - over[0] + 1) + " ticks, it passes in " + passing);
    }

    @Test
    void twoAcrossFromOneAnotherCutTogether()
    {
        for (double aside = -4; aside <= 4; aside += 0.5)
        {
            // Whoever stands to one's right stands to the other's left
            assertEquals(firstCut(Form.SWEEP, 1, STATION, aside), firstCut(Form.SWEEP, -1, STATION, -aside));
            for (double ticks = 0; ticks <= Form.SWEEP.windup + Form.SWEEP.blow; ticks += 0.5)
            {
                if (ticks < Form.SWEEP.windup)
                    continue;
                assertEquals(GisantForms.aim(Form.SWEEP, 1, ticks).round(), -GisantForms.aim(Form.SWEEP, -1, ticks).round(), 1e-9);
            }
        }
    }

    @Test
    void oneAloneSweepsThereAndBack()
    {
        int from = Form.BOTH.windup + SWEEP_TICKS;
        boolean there = false, back = false;
        for (int tick = 0; tick <= Form.BOTH.ticks(); tick++)
        {
            boolean cut = GisantForms.cuts(Form.BOTH, 1, tick, 5, 0, 0, TALL, GIRTH);
            there |= cut && tick <= from;
            back |= cut && tick > from;
        }
        assertTrue(there && back);
    }

    @Test
    void aCleaveCutsOneLineOnce()
    {
        assertEquals(1, cuts(Form.CLEAVE, 1, 6, 0, 0));
        assertEquals(1, cuts(Form.CLEAVE, 1, 6, 0, 1.1), "a jump should not clear it");
        assertEquals(0, cuts(Form.CLEAVE, 1, 6, CLEAVE_HALF + GIRTH + 0.05, 0));
        assertEquals(0, cuts(Form.CLEAVE, 1, 1, 0, 0));
        assertEquals(0, cuts(Form.CLEAVE, 1, -6, 0, 0));
    }

    @Test
    void theBladeNeverLeapsAndComesBackToItsSide()
    {
        for (var form : Form.values())
        {
            for (int side = -1; side <= 1; side += 2)
            {
                var last = GisantForms.aim(form, side, 0);
                assertEquals(GisantForms.CARRIED, last);
                for (int tick = 1; tick <= form.ticks(); tick++)
                {
                    var next = GisantForms.aim(form, side, tick);
                    assertTrue(Math.abs(next.round() - last.round()) < 32, form + " leaps round at " + tick + " from " + last + " to " + next);
                    assertTrue(Math.abs(next.up() - last.up()) < 80, form + " leaps up at " + tick + " from " + last + " to " + next);
                    last = next;
                }
                assertEquals(GisantForms.CARRIED.round(), last.round(), 1e-6);
                assertEquals(GisantForms.CARRIED.up(), last.up(), 1e-6);
            }
        }
    }
}
