package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HallGroundTest
{
    /** Floors a block thick with their tops at these heights. */
    private static HallGround floors(int... tops)
    {
        return (x, y, z) ->
        {
            for (int top : tops)
            {
                if (y == top - 1)
                    return true;
            }
            return false;
        };
    }

    @Test
    void itStandsOnWhatLiesNearest()
    {
        assertEquals(64, floors(64).groundNear(0.5, 64, 0.5, 6));
        // Half a block under one floor and further over another
        assertEquals(68, floors(62, 68).groundNear(0.5, 65.5, 0.5, 6));
        assertEquals(62, floors(62, 68).groundNear(0.5, 64.5, 0.5, 6));
        for (double y = 60; y < 70; y += 0.25)
        {
            double nearest = Math.abs(62 - y) <= Math.abs(68 - y) ? 62 : 68;
            if (Math.abs(62 - y) != Math.abs(68 - y))
                assertEquals(nearest, floors(62, 68).groundNear(0.5, y, 0.5, 12), "From " + y);
        }
    }

    @Test
    void nothingFurtherThanItsSpanIsReached()
    {
        assertEquals(60, floors(60).groundNear(0.5, 64, 0.5, 4));
        assertTrue(Double.isNaN(floors(60).groundNear(0.5, 64.5, 0.5, 4)));
        assertTrue(Double.isNaN(floors(69).groundNear(0.5, 64.5, 0.5, 4)));
    }

    @Test
    void aSlabCountsByItsTop()
    {
        var ground = new HallGround()
        {
            @Override
            public boolean solid(int x, int y, int z)
            {
                return y == 60 || y == 66;
            }

            @Override
            public double top(int x, int y, int z)
            {
                return y == 66 ? 66.5 : 61;
            }
        };
        assertEquals(66.5, ground.groundNear(0.5, 63.9, 0.5, 8));
        assertEquals(61, ground.groundNear(0.5, 63.6, 0.5, 8));
    }

    @Test
    void whereSomethingLiesLowOverItNothingStands()
    {
        HallGround ground = (x, y, z) -> y == 63 || y == 65 || y == 57;
        assertEquals(66, ground.groundNear(0.5, 64, 0.5, 8));
    }
}
