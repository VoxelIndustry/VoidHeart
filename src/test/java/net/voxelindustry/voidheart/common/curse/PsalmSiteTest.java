package net.voxelindustry.voidheart.common.curse;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PsalmSiteTest
{
    private static final int FLOOR = 64;

    @Test
    void plotLiesOnLevelGroundAtTheRightDistanceRunningAway()
    {
        var terrain = new Flat(Set.of());
        for (long seed = 0; seed < 200; seed++)
        {
            var plot = PsalmSite.find(terrain, 0.5, FLOOR, 0.5, 0, false, seed);
            assertThat(plot).isNotNull();
            assertThat(plot.y()).isEqualTo(FLOOR);
            double distance = Math.hypot(plot.x() + 0.5 - 0.5, plot.z() + 0.5 - 0.5);
            assertThat(distance).isBetween(PsalmSite.MIN_DISTANCE - 1.0, PsalmSite.MAX_DISTANCE + 1.0);
            assertThat(Math.abs(plot.stepX()) + Math.abs(plot.stepZ())).isEqualTo(1);

            var head = plot.headstone();
            double headDistance = Math.hypot(head.getX() + 0.5 - 0.5, head.getZ() + 0.5 - 0.5);
            assertThat(headDistance).as("the headstone at the far end").isGreaterThan(distance);
        }
    }

    @Test
    void outOfViewKeepsBehindOrBeside()
    {
        var terrain = new Flat(Set.of());
        for (long seed = 0; seed < 200; seed++)
        {
            // Yaw 0 looks toward +Z
            var plot = PsalmSite.find(terrain, 0.5, FLOOR, 0.5, 0, true, seed);
            assertThat(plot).isNotNull();
            double toZ = plot.z() + 0.5 - 0.5;
            double toX = plot.x() + 0.5 - 0.5;
            assertThat(toZ / Math.hypot(toX, toZ)).as("not ahead").isLessThan(Math.cos(Math.toRadians(70)));
        }
    }

    @Test
    void walledInHasNoPlot()
    {
        var walls = new HashSet<Long>();
        for (int x = -12; x <= 12; x++)
            for (int z = -12; z <= 12; z++)
                if (Math.max(Math.abs(x), Math.abs(z)) >= 2)
                    for (int y = FLOOR; y < FLOOR + 6; y++)
                        walls.add(key(x, y, z));
        assertThat(PsalmSite.find(new Flat(walls), 0.5, FLOOR, 0.5, 0, false, 1)).isNull();
    }

    @Test
    void neverOnAStep()
    {
        var steps = new HashSet<Long>();
        // Every other column raised a block, so no three cells in a row share a height
        for (int x = -12; x <= 12; x++)
            for (int z = -12; z <= 12; z++)
                if (Math.floorMod(x + z, 2) == 0)
                    steps.add(key(x, FLOOR, z));
        assertThat(PsalmSite.find(new Flat(steps), 0.5, FLOOR, 0.5, 0, false, 3)).isNull();
    }

    @Test
    void ledgeOverTheFirstCellLeavesTheGroundBelow()
    {
        // A lone block floats over the first cell, with room under it
        var ledge = new Flat(Set.of(key(0, FLOOR + 2, 0)));
        var plot = PsalmSite.highestFitting(ledge, 0, FLOOR + 1, 0, 1, 0);
        assertThat(plot).isNotNull();
        assertThat(plot.y()).isEqualTo(FLOOR);

        var shelf = new Flat(Set.of(key(0, FLOOR + 2, 0), key(1, FLOOR + 2, 0), key(2, FLOOR + 2, 0)));
        assertThat(PsalmSite.highestFitting(shelf, 0, FLOOR + 1, 0, 1, 0).y()).as("a whole strip higher up still comes first").isEqualTo(FLOOR + 3);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0xFFFF) << 32 | ((long) y & 0xFFFF) << 16 | (z & 0xFFFF);
    }

    /**
     * Solid below {@link #FLOOR}, air above, except for the given solid cells.
     */
    private record Flat(Set<Long> solid) implements PsalmSite.Terrain
    {
        @Override
        public boolean standsOn(int x, int y, int z)
        {
            return y < FLOOR || solid.contains(key(x, y, z));
        }

        @Override
        public boolean open(int x, int y, int z)
        {
            return y >= FLOOR && !solid.contains(key(x, y, z));
        }
    }
}
