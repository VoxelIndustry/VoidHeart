package net.voxelindustry.voidheart.common.content.carving;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CarvingTest
{
    private static final CarvingKind KIND = CarvingKind.DAEDALUS;
    private static final BlockPos ANCHOR = new BlockPos(10, 64, -20);

    @Test
    void theDaedalusCarvingBreaksIntoThirtyTwoPiecesOfLikeSize()
    {
        var pattern = KIND.pattern();
        assertEquals(48, pattern.width());
        assertEquals(64, pattern.height());
        assertEquals(32, pattern.pieces());
        double mean = pattern.width() * pattern.height() / (double) pattern.pieces();
        for (int cell = 0; cell < pattern.pieces(); cell++)
        {
            assertTrue(pattern.size(cell) > mean * 0.5, "cell " + cell + " is too small: " + pattern.size(cell));
            assertTrue(pattern.size(cell) < mean * 1.8, "cell " + cell + " is too large: " + pattern.size(cell));
        }
    }

    @Test
    void everyFragmentIsOnePiece()
    {
        var pattern = KIND.pattern();
        for (int cell = 0; cell < pattern.pieces(); cell++)
        {
            int start = -1;
            for (int i = 0; i < pattern.width() * pattern.height() && start < 0; i++)
                if (pattern.cellAt(i % pattern.width(), i / pattern.width()) == cell)
                    start = i;
            var seen = new BitSet();
            var queue = new ArrayDeque<Integer>();
            queue.add(start);
            seen.set(start);
            while (!queue.isEmpty())
            {
                int i = queue.poll();
                int u = i % pattern.width();
                int v = i / pattern.width();
                int[][] around = { { u - 1, v }, { u + 1, v }, { u, v - 1 }, { u, v + 1 } };
                for (var next : around)
                {
                    if (next[0] < 0 || next[1] < 0 || next[0] >= pattern.width() || next[1] >= pattern.height())
                        continue;
                    int j = next[1] * pattern.width() + next[0];
                    if (!seen.get(j) && pattern.cellAt(next[0], next[1]) == cell)
                    {
                        seen.set(j);
                        queue.add(j);
                    }
                }
            }
            assertEquals(pattern.size(cell), seen.cardinality(), "cell " + cell + " is split");
        }
    }

    @Test
    void thePatternIsTheSameEveryTime()
    {
        var again = CarvingPattern.of(3, 4, 32, 0x0DAEDA1C5L);
        var pattern = KIND.pattern();
        for (int v = 0; v < pattern.height(); v++)
            for (int u = 0; u < pattern.width(); u++)
                assertEquals(pattern.cellAt(u, v), again.cellAt(u, v));
    }

    @Test
    void edgesWanderRatherThanRunStraight()
    {
        // A pure voronoi split cuts straight lines; broken stone does not, so many seams step sideways more than once
        var pattern = KIND.pattern();
        int turns = 0;
        for (int v = 1; v < pattern.height() - 1; v++)
            for (int u = 1; u < pattern.width() - 1; u++)
                if (pattern.cellAt(u, v) != pattern.cellAt(u + 1, v) && pattern.cellAt(u, v + 1) == pattern.cellAt(u + 1, v + 1))
                    turns++;
        assertTrue(turns > 40, "only " + turns + " turns");
    }

    @Test
    void aFragmentFillsTheCellItIsHeldOnOrElseTheNearestEmptyOne()
    {
        var pattern = KIND.pattern();
        var filled = new BitSet();
        int here = pattern.cellAt(20, 30);
        assertEquals(here, pattern.cellFor(20, 30, filled));
        filled.set(here);
        int next = pattern.cellFor(20, 30, filled);
        assertNotEquals(here, next);
        assertNotEquals(-1, next);
        filled.set(0, pattern.pieces());
        assertEquals(-1, pattern.cellFor(20, 30, filled));
    }

    @Test
    void theFrameRisesFromTheMiddleOfItsBottomRowOnEveryWall()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var frame = CarvingFrame.of(KIND, ANCHOR, facing);
            assertEquals(ANCHOR, frame.block(1, 3), facing.toString());
            assertEquals(ANCHOR.above(3), frame.block(1, 0));
            assertEquals(ANCHOR.relative(frame.right(), -1), frame.block(0, 3));
            assertEquals(12, new HashSet<>(frame.blocks()).size());
            for (int row = 0; row < 4; row++)
                for (int column = 0; column < 3; column++)
                    assertArrayEquals(new int[] { column, row }, frame.cellOf(frame.block(column, row)));
            assertNull(frame.cellOf(ANCHOR.below()));
            assertNull(frame.cellOf(ANCHOR.relative(facing)));
        }
    }

    @Test
    void aPointOnThePanelFindsItsPixelBackOnEveryWall()
    {
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var frame = CarvingFrame.of(KIND, ANCHOR, facing);
            for (int v = 0; v < 64; v += 5)
            {
                for (int u = 0; u < 48; u += 7)
                {
                    var point = frame.at(u + 0.5, v + 0.5, 0);
                    // The block whose face holds the point is the one behind it
                    var block = BlockPos.containing(point.subtract(facing.getStepX() * 0.5, 0, facing.getStepZ() * 0.5));
                    assertArrayEquals(new int[] { u, v }, frame.pixelOf(block, facing, point), facing + " " + u + "," + v);
                }
            }
            assertNull(frame.pixelOf(ANCHOR, facing.getOpposite(), Vec3.atCenterOf(ANCHOR)));
        }
    }

    @Test
    void theLeftOfThePanelIsOnTheViewersLeft()
    {
        // Seen from the south, looking north, left is west
        var frame = CarvingFrame.of(KIND, ANCHOR, Direction.SOUTH);
        assertTrue(frame.at(0, 0, 0).x < frame.at(47, 0, 0).x);
        assertTrue(frame.at(0, 0, 0).y > frame.at(0, 63, 0).y);
    }

    @Test
    void theFirstFragmentBeginsACarvingAndTheNextFillIt()
    {
        var face = Direction.NORTH;
        var hit = new Vec3(ANCHOR.getX() + 0.5, ANCHOR.getY() + 0.5, ANCHOR.getZ());
        var first = CarvingPlacement.target(KIND, List.of(), ANCHOR, face, hit);
        var start = assertInstanceOf(CarvingPlacement.Start.class, first);
        assertEquals(ANCHOR, start.frame().anchor());
        var carving = Carving.begun(1, KIND, start.frame(), start.cell());

        var again = CarvingPlacement.target(KIND, List.of(carving), ANCHOR, face, hit);
        var fill = assertInstanceOf(CarvingPlacement.Fill.class, again);
        assertNotEquals(start.cell(), fill.cell());

        var top = ANCHOR.above(3);
        var onTop = CarvingPlacement.target(KIND, List.of(carving), top, face, new Vec3(top.getX() + 0.5, top.getY() + 0.9, top.getZ()));
        assertInstanceOf(CarvingPlacement.Fill.class, onTop);
    }

    @Test
    void anUnfinishedCarvingNearbyKeepsAFragmentOffItsPanelFromStartingAnother()
    {
        var face = Direction.NORTH;
        var carving = Carving.begun(1, KIND, CarvingFrame.of(KIND, ANCHOR, face), 0);
        var beside = ANCHOR.west(3);
        var hit = new Vec3(beside.getX() + 0.5, beside.getY() + 0.5, beside.getZ());
        assertEquals(CarvingPlacement.Refusal.OFF_THE_PANEL, CarvingPlacement.target(KIND, List.of(carving), beside, face, hit));

        var far = ANCHOR.west(20);
        var farHit = new Vec3(far.getX() + 0.5, far.getY() + 0.5, far.getZ());
        assertInstanceOf(CarvingPlacement.Start.class, CarvingPlacement.target(KIND, List.of(carving), far, face, farHit));

        var whole = carving;
        for (int cell = 0; cell < KIND.pieces(); cell++)
            whole = whole.with(cell);
        assertTrue(whole.isComplete());
        // Beside a finished carving another may begin, so long as the two do not share a face
        var touching = ANCHOR.west(2);
        assertEquals(CarvingPlacement.Refusal.OVERLAPS,
                CarvingPlacement.target(KIND, List.of(whole), touching, face, new Vec3(touching.getX() + 0.5, touching.getY() + 0.5, touching.getZ())));
        var clear = ANCHOR.west(3);
        assertInstanceOf(CarvingPlacement.Start.class,
                CarvingPlacement.target(KIND, List.of(whole), clear, face, new Vec3(clear.getX() + 0.5, clear.getY() + 0.5, clear.getZ())));
        assertEquals(CarvingPlacement.Refusal.COMPLETE, CarvingPlacement.target(KIND, List.of(whole), ANCHOR, face, new Vec3(ANCHOR.getX() + 0.5, ANCHOR.getY() + 0.5, ANCHOR.getZ())));
    }

    @Test
    void aFragmentOnlyFillsItsOwnMural()
    {
        var face = Direction.NORTH;
        var hit = new Vec3(ANCHOR.getX() + 0.5, ANCHOR.getY() + 0.5, ANCHOR.getZ());
        for (var kind : CarvingKind.values())
        {
            var carving = Carving.begun(1, kind, CarvingFrame.of(kind, ANCHOR, face), 0);
            for (var other : CarvingKind.values())
            {
                var target = CarvingPlacement.target(other, List.of(carving), ANCHOR, face, hit);
                if (other == kind)
                    assertInstanceOf(CarvingPlacement.Fill.class, target);
                else
                    assertEquals(CarvingPlacement.Refusal.OTHER_MURAL, target, other + " on " + kind);
            }
        }
    }

    @Test
    void floorsAndCeilingsTakeNoCarving()
    {
        var hit = Vec3.atCenterOf(ANCHOR).add(0, 0.5, 0);
        assertEquals(CarvingPlacement.Refusal.NOT_A_WALL, CarvingPlacement.target(KIND, List.of(), ANCHOR, Direction.UP, hit));
    }

    @Test
    void breakingABlockLosesTheFragmentsThatTouchIt()
    {
        var carving = Carving.begun(1, KIND, CarvingFrame.of(KIND, ANCHOR, Direction.EAST), 0);
        for (int cell = 1; cell < KIND.pieces(); cell++)
            carving = carving.with(cell);
        // The bottom middle block, row 3 and column 1
        long block = 1L << (3 * 3 + 1);
        var broken = carving.without(block);
        assertFalse(broken.isComplete());
        for (int cell = 0; cell < KIND.pieces(); cell++)
            assertEquals((KIND.pattern().blocksOf(cell) & block) == 0, broken.isFilled(cell));
        int lost = KIND.pieces() - broken.count();
        assertTrue(lost >= 1 && lost <= 8, lost + " lost");
    }
}
