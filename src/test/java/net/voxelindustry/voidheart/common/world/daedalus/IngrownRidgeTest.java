package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class IngrownRidgeTest
{
    private static final int FEET = 65;

    /** A flat floor under y {@value #FEET}, open above, with blocks set where asked. */
    private static final class Room implements IngrownRidge.Ground
    {
        private final Set<Long> solid = new HashSet<>();
        private final Set<Long> holes = new HashSet<>();

        Room block(int x, int y, int z)
        {
            solid.add(key(x, y, z));
            return this;
        }

        Room hole(int x, int z)
        {
            holes.add(key(x, FEET - 1, z));
            return this;
        }

        private static long key(int x, int y, int z)
        {
            return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | (long) z & 0xFFFFF;
        }

        @Override
        public boolean isFloor(int x, int y, int z)
        {
            return y == FEET - 1 && !holes.contains(key(x, y, z)) || solid.contains(key(x, y, z));
        }

        @Override
        public boolean isOpen(int x, int y, int z)
        {
            return y >= FEET && !solid.contains(key(x, y, z));
        }
    }

    @Test
    void runsTenBlocksTowardTheFoeFromPastItsSlab()
    {
        var cells = IngrownRidge.line(0.5, 0.5, FEET, 20.5, 0.5, new Room());
        assertThat(cells).hasSize(IngrownRidge.REACH);
        assertThat(cells.getFirst().x()).isEqualTo(2);
        assertThat(cells.getLast().x()).isEqualTo(11);
        assertThat(cells).allSatisfy(cell ->
        {
            assertThat(cell.z()).isZero();
            assertThat(cell.y()).isEqualTo(FEET);
        });
    }

    @Test
    void risesACellAtATimeAfterThrowing()
    {
        var cells = IngrownRidge.line(0.5, 0.5, FEET, 0.5, -20.5, new Room());
        for (int index = 0; index < cells.size(); index++)
        {
            var cell = cells.get(index);
            assertThat(cell.risesAt()).isEqualTo(IngrownRidge.THROW_LEAD + index * IngrownRidge.TICKS_PER_CELL);
            assertThat(cell.throwAt()).isEqualTo(cell.risesAt() - IngrownRidge.THROW_LEAD).isGreaterThanOrEqualTo(0);
        }
        assertThat(IngrownRidge.duration(cells)).isEqualTo(cells.getLast().risesAt());
    }

    @Test
    void aDiagonalLeavesNoGapAPlayerCouldStepThrough()
    {
        var cells = IngrownRidge.line(0.5, 0.5, FEET, 10.5, 7.5, new Room());
        assertThat(cells).hasSizeGreaterThan(6);
        for (int index = 1; index < cells.size(); index++)
        {
            var previous = cells.get(index - 1);
            var cell = cells.get(index);
            // Each cell touches the one before, at a side or a corner
            assertThat(Math.abs(cell.x() - previous.x())).isLessThanOrEqualTo(1);
            assertThat(Math.abs(cell.z() - previous.z())).isLessThanOrEqualTo(1);
            assertThat(cell.x() != previous.x() || cell.z() != previous.z()).isTrue();
        }
    }

    @Test
    void stopsAtAWallAPropOrADrop()
    {
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, 20.5, 0.5, new Room().block(6, FEET, 0))).extracting(IngrownRidge.Cell::x).containsExactly(2, 3, 4, 5);
        // Something knee-high stops it as surely as a wall: there is no room for both blocks
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, 20.5, 0.5, new Room().block(4, FEET + 1, 0))).extracting(IngrownRidge.Cell::x).containsExactly(2, 3);
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, 20.5, 0.5, new Room().hole(5, 0))).extracting(IngrownRidge.Cell::x).containsExactly(2, 3, 4);
    }

    @Test
    void aWallAtACornerItCrossesStopsIt()
    {
        // Toward (-5.5, -2) it steps from (-8, -3) to (-9, -4), crossing (-8, -4) between them
        var clear = IngrownRidge.line(0.5, 0.5, FEET, -5.5, -2, new Room());
        assertThat(clear).extracting(cell -> cell.x() + "," + cell.z()).containsSubsequence("-8,-3", "-9,-4");
        var walled = IngrownRidge.line(0.5, 0.5, FEET, -5.5, -2, new Room().block(-8, FEET, -4));
        assertThat(walled.getLast()).extracting(IngrownRidge.Cell::x, IngrownRidge.Cell::z).containsExactly(-8, -3);
        // The other cell beside that corner is off its line, and walling it leaves the ridge as it was
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, -5.5, -2, new Room().block(-9, FEET, -3))).hasSameSizeAs(clear);
    }

    @Test
    void nothingRisesRightUnderItOrWithNoWayToGo()
    {
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, 0.5, 0.5, new Room())).isEmpty();
        assertThat(IngrownRidge.line(0.5, 0.5, FEET, 20.5, 0.5, new Room().block(2, FEET, 0))).isEmpty();
    }

    @Test
    void throwsUpAndAwayFromTheLine()
    {
        // Running east, north is the left
        double[] north = IngrownRidge.throwOf(0.5, 0.5, 20.5, 0.5, 6, 0.2);
        assertThat(north[1]).isEqualTo(IngrownRidge.THROW_UP);
        assertThat(north[0]).isZero();
        assertThat(north[2]).isEqualTo(-IngrownRidge.THROW_ASIDE);

        double[] south = IngrownRidge.throwOf(0.5, 0.5, 20.5, 0.5, 6, 0.9);
        assertThat(south[2]).isEqualTo(IngrownRidge.THROW_ASIDE);

        double[] onTheLine = IngrownRidge.throwOf(0.5, 0.5, 20.5, 0.5, 6, 0.5);
        assertThat(onTheLine[2]).isEqualTo(-IngrownRidge.THROW_ASIDE);
    }
}
