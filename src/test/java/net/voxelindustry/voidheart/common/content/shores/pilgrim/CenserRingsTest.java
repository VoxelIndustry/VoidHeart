package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CenserRingsTest
{
    @Test
    void aJumpRingsAndAStepDownDoesNot()
    {
        assertTrue(CenserRings.rings(CenserRings.JUMP, CenserRings.REST), "Landing from a jump in place should send a ring");
        assertFalse(CenserRings.rings(0.5, CenserRings.REST), "Stepping down a stair or a slab should send none");
        assertTrue(CenserRings.rings(1.0, CenserRings.REST), "Dropping off a block's ledge should send a ring");
        assertFalse(CenserRings.rings(10, CenserRings.REST - 1), "A ring should need a moment's rest after the last");
    }

    @Test
    void aLongerFallReachesFurtherAndStrikesHarderUpToABound()
    {
        assertEquals(CenserRings.FIRST_REACH, CenserRings.reach(CenserRings.JUMP), 1e-9, "A jump's ring should reach its first reach");
        assertEquals(CenserRings.FIRST_DAMAGE, CenserRings.damage(CenserRings.JUMP), 1e-6, "A jump's ring should strike its first blow");
        assertEquals(CenserRings.FIRST_REACH, CenserRings.reach(1.0), 1e-9, "A drop shorter than a jump should reach no less than a jump");
        double last = 0;
        for (double fell = CenserRings.JUMP; fell < 30; fell += 0.5)
        {
            double reach = CenserRings.reach(fell);
            assertTrue(reach >= last, "A longer fall should never reach less");
            assertTrue(reach <= CenserRings.FARTHEST && CenserRings.damage(fell) <= CenserRings.HARDEST, "A fall's ring should keep within its bounds");
            last = reach;
        }
        assertEquals(CenserRings.FARTHEST, CenserRings.reach(30), 1e-9, "A great fall should reach the furthest");
        assertEquals(CenserRings.HARDEST, CenserRings.damage(30), 1e-6, "A great fall should strike the hardest");
        assertTrue(CenserRings.reach(5) > CenserRings.reach(2), "Five blocks fallen should reach further than two");
    }

    @Test
    void itsBandPassesOverEveryPlaceWithinItsReach()
    {
        double reach = CenserRings.reach(CenserRings.JUMP);
        for (double distance = 0; distance <= reach; distance += 0.05)
        {
            boolean swept = false;
            for (int age = 1; age <= Math.ceil(reach / CenserRings.SPEED) + 2; age++)
                swept |= CenserRings.sweeps(age, distance);
            assertTrue(swept, "The band should pass over " + distance);
        }
        assertFalse(CenserRings.sweeps(1, reach), "The band should not reach its edge as it rises");
    }
}
