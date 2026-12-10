package net.voxelindustry.voidheart.client.curse;

import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class KnellLayoutTest
{
    private static final int FLOOR = 64;

    @Test
    void walksIntoTheWallAheadAndEndsOnItsFace()
    {
        // A wall two blocks high across z = 8, yaw 0 walking toward +Z
        var terrain = new Flat(wall(8, 2));
        var trail = KnellLayout.towardWall(terrain, 0.5, 0.5, FLOOR, 0, 30, true, 1);

        var last = trail.getLast();
        assertThat(last.onWall()).isTrue();
        assertThat(last.wallZ()).as("the face looking back at the walker").isEqualTo(-1);
        assertThat(last.z()).isEqualTo(8);
        assertThat(last.y()).isEqualTo(FLOOR + KnellLayout.WALL_LIFT);
        for (var print : trail.subList(0, trail.size() - 1))
        {
            assertThat(print.onWall()).isFalse();
            assertThat(print.y()).isEqualTo(FLOOR);
            assertThat(print.z()).isLessThan(8);
        }
        assertThat(trail.get(trail.size() - 2).z()).as("the last floor print at the wall's foot").isGreaterThan(8 - KnellLayout.STRIDE - 0.01);
    }

    @Test
    void feetAlternateEitherSideOfTheLine()
    {
        var trail = KnellLayout.walk(new Flat(Set.of()), 0.5, 0.5, FLOOR, 0, 8, true, 1);
        assertThat(trail).hasSize(8);
        for (int i = 0; i < trail.size(); i++)
        {
            var print = trail.get(i);
            assertThat(print.left()).isEqualTo(i % 2 == 0);
            // Facing +Z, the left foot falls toward +X
            assertThat(print.x()).isCloseTo(print.left() ? 0.5 + KnellLayout.SPREAD : 0.5 - KnellLayout.SPREAD, org.assertj.core.data.Offset.offset(1.0E-9));
            assertThat(print.z()).isCloseTo(0.5 + KnellLayout.STRIDE * (i + 1), org.assertj.core.data.Offset.offset(1.0E-9));
        }
    }

    @Test
    void climbsABlockAndDropsAFew()
    {
        // A step up a block from z 3, then from z 6 on the ground two below the floor, three below the step
        var solid = new HashSet<Long>();
        for (int x = -2; x <= 2; x++)
            for (int z = 3; z < 6; z++)
                solid.add(key(x, FLOOR, z));
        var trail = KnellLayout.walk(new Holed(solid, 6, 2), 0.5, 0.5, FLOOR, 0, 12, true, 1);
        assertThat(trail).isNotEmpty();
        assertThat(trail.stream().filter(print -> print.z() >= 3 && print.z() < 6)).allMatch(print -> print.y() == FLOOR + 1);
        assertThat(trail.stream().filter(print -> print.z() >= 6)).isNotEmpty().allMatch(print -> print.y() == FLOOR - 2);
    }

    @Test
    void stopsUnderALintelWithoutAPrintInTheAir()
    {
        // A block at head height across z = 8, open at the feet beneath it
        var lintel = new HashSet<Long>();
        for (int x = -20; x <= 20; x++)
            lintel.add(key(x, FLOOR + 1, 8));
        var trail = KnellLayout.towardWall(new Flat(lintel), 0.5, 0.5, FLOOR, 0, 30, true, 1);
        assertThat(trail).isNotEmpty().allMatch(print -> !print.onWall() && print.z() < 8);
    }

    @Test
    void stopsAtACliffWithoutAPrintOnAnything()
    {
        var trail = KnellLayout.walk(new Holed(Set.of(), 4, 10), 0.5, 0.5, FLOOR, 0, 20, true, 1);
        assertThat(trail).allMatch(print -> !print.onWall() && print.z() < 4);
    }

    @Test
    void turnsTowardAWallBesideWhenNoneIsAhead()
    {
        // Open ahead toward +Z, a wall at x = -6 to the right of a walker facing +Z
        var solid = new HashSet<Long>();
        for (int z = -20; z <= 20; z++)
            for (int y = FLOOR; y < FLOOR + 3; y++)
                solid.add(key(-6, y, z));
        var trail = KnellLayout.towardWall(new Flat(solid), 0.5, 0.5, FLOOR, 0, 12, true, 1);
        assertThat(trail.getLast().onWall()).isTrue();
        assertThat(trail.getLast().wallX()).isEqualTo(1);
    }

    @Test
    void goesStraightOnWhenNoWallStandsNear()
    {
        var trail = KnellLayout.towardWall(new Flat(Set.of()), 0.5, 0.5, FLOOR, 0, 10, true, 1);
        assertThat(trail).hasSize(10).noneMatch(KnellLayout.Print::onWall);
        assertThat(trail.getLast().z()).isGreaterThan(7);
    }

    private static Set<Long> wall(int z, int height)
    {
        var solid = new HashSet<Long>();
        for (int x = -20; x <= 20; x++)
            for (int y = FLOOR; y < FLOOR + height; y++)
                solid.add(key(x, y, z));
        return solid;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0xFFFF) << 32 | ((long) y & 0xFFFF) << 16 | (z & 0xFFFF);
    }

    /**
     * Solid below {@link #FLOOR}, air above, except for the given solid cells.
     */
    private static class Flat implements PsalmSite.Terrain
    {
        final Set<Long> solid;

        Flat(Set<Long> solid)
        {
            this.solid = solid;
        }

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

    /**
     * {@link Flat}, but from {@code fromZ} on the ground lies {@code depth} blocks lower.
     */
    private static final class Holed extends Flat
    {
        private final int fromZ;
        private final int depth;

        Holed(Set<Long> solid, int fromZ, int depth)
        {
            super(solid);
            this.fromZ = fromZ;
            this.depth = depth;
        }

        @Override
        public boolean standsOn(int x, int y, int z)
        {
            if (z >= fromZ)
                return y < FLOOR - depth;
            return super.standsOn(x, y, z);
        }

        @Override
        public boolean open(int x, int y, int z)
        {
            if (z >= fromZ)
                return y >= FLOOR - depth;
            return super.open(x, y, z);
        }
    }
}
