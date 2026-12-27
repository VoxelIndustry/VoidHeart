package net.voxelindustry.voidheart.common.content.altar.ring;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class AccretionRingTest
{
    private static final Predicate<BlockPos> NO_ALTAR = offset -> false;

    private static Set<BlockPos> rings(int... heights)
    {
        var blocks = new HashSet<BlockPos>();
        for (int height : heights)
        {
            for (int piece = 1; piece <= RingLayout.PIECES; piece++)
                blocks.add(RingLayout.offset(piece).above(height));
        }
        return blocks;
    }

    private static Predicate<BlockPos> altarAt(int height)
    {
        return offset -> offset.equals(new BlockPos(0, height, 0));
    }

    @Test
    void layout_isSixteenBlocksAroundAnOpenMiddle()
    {
        var offsets = rings(0);

        assertThat(offsets).hasSize(16).doesNotContain(BlockPos.ZERO, new BlockPos(1, 0, 1));
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
            assertThat(RingLayout.pieceAt(RingLayout.offset(piece))).isEqualTo(piece);
        assertThat(RingLayout.pieceAt(BlockPos.ZERO)).isZero();
    }

    @Test
    void find_takesAWholeRingFromThreeToEightUp()
    {
        for (int height = 0; height <= 10; height++)
            assertThat(RingLayout.find(0, rings(height)::contains, NO_ALTAR)).as("a ring %s up", height).isEqualTo(height >= 3 && height <= 8 ? height : 0);
    }

    @Test
    void find_wantsEveryBlock()
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            var blocks = rings(5);
            blocks.remove(RingLayout.offset(piece).above(5));
            assertThat(RingLayout.find(5, blocks::contains, NO_ALTAR)).as("without piece %s", piece).isZero();
        }
    }

    @Test
    void find_keepsTheRingItHas_andElseTakesTheLowest()
    {
        var blocks = rings(4, 6);

        assertThat(RingLayout.find(0, blocks::contains, NO_ALTAR)).isEqualTo(4);
        assertThat(RingLayout.find(6, blocks::contains, NO_ALTAR)).isEqualTo(6);
        assertThat(RingLayout.find(6, rings(4)::contains, NO_ALTAR)).isEqualTo(4);
    }

    @Test
    void find_leavesTheRingToTheNearestAltarUnderIt()
    {
        // The other altar stands between, whether or not it is itself far enough under the ring
        assertThat(RingLayout.find(0, rings(7)::contains, altarAt(3))).isZero();
        assertThat(RingLayout.find(7, rings(7)::contains, altarAt(6))).isZero();
        // One over the ring takes nothing from it
        assertThat(RingLayout.find(0, rings(4)::contains, altarAt(5))).isEqualTo(4);
    }

    @Test
    void begun_isWhereMostBlocksLie()
    {
        assertThat(RingLayout.begun(offset -> false)).isEqualTo(RingLayout.LOWEST);
        assertThat(RingLayout.begun(Set.of(RingLayout.offset(1).above(6))::contains)).isEqualTo(6);
        assertThat(RingLayout.begun(Set.of(RingLayout.offset(1).above(4), RingLayout.offset(1).above(7), RingLayout.offset(2).above(7))::contains)).isEqualTo(7);
    }

    @Test
    void balance_isThreeTimesAsFast()
    {
        assertThat(RingBalance.eatingTime(60, false)).isEqualTo(60);
        assertThat(RingBalance.eatingTime(60, true)).isEqualTo(20);
    }

    @Test
    void extraPull_staysWithinRoomAndWhatTheSourceHolds()
    {
        assertThat(RingBalance.extraPull(250, 3, 6_000, 10_000)).isEqualTo(500);
        assertThat(RingBalance.extraPull(250, 1, 6_000, 10_000)).isZero();
        assertThat(RingBalance.extraPull(250, 3, 400, 10_000)).isEqualTo(150);
        assertThat(RingBalance.extraPull(250, 3, 6_000, 90)).isEqualTo(90);
        assertThat(RingBalance.extraPull(250, 3, 6_000, 0)).isZero();
    }

    @Test
    void pieces_stayInTheirBlocks_andMeetAcrossThem()
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            assertThat(RingGeometry.piece(piece)).as("piece %s", piece).isNotEmpty().allSatisfy(box ->
            {
                assertThat(box.x0()).isBetween(0, box.x1() - 1);
                assertThat(box.z0()).isBetween(0, box.z1() - 1);
                assertThat(box.x1()).isLessThanOrEqualTo(16);
                assertThat(box.z1()).isLessThanOrEqualTo(16);
            });
            assertThat(RingGeometry.shape(piece).isEmpty()).isFalse();
        }

        // Every pixel of the hoop lies in a block of the ring, so none is lost inside the square: each band closes on itself
        for (var skin : RingGeometry.Skin.values())
        {
            var filled = new HashSet<Long>();
            for (int piece = 1; piece <= RingLayout.PIECES; piece++)
            {
                var offset = RingLayout.offset(piece);
                for (var box : RingGeometry.piece(piece))
                {
                    if (box.skin() != skin)
                        continue;
                    for (int x = box.x0(); x < box.x1(); x++)
                        for (int z = box.z0(); z < box.z1(); z++)
                            filled.add(BlockPos.asLong(offset.getX() * 16 + x, 0, offset.getZ() * 16 + z));
                }
            }
            var reached = new HashSet<Long>();
            var queue = new java.util.ArrayDeque<Long>();
            var first = filled.iterator().next();
            reached.add(first);
            queue.add(first);
            while (!queue.isEmpty())
            {
                var at = queue.poll();
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    var next = BlockPos.offset(at, side);
                    if (filled.contains(next) && reached.add(next))
                        queue.add(next);
                }
            }
            assertThat(reached).as("%s joined up", skin).hasSameSizeAs(filled);
        }
    }

    @Test
    void outline_cutsCornersInHalfBlockSteps()
    {
        assertThat(RingGeometry.outline(40, 0)).isEqualTo(40);
        assertThat(RingGeometry.outline(40, 24)).isEqualTo(40);
        assertThat(RingGeometry.outline(32, 32)).isEqualTo(40);
        assertThat(RingGeometry.outline(-24, 40)).isEqualTo(40);
        assertThat(RingGeometry.outline(36, 32)).isGreaterThan(40);
    }

    @Test
    void track_runsOneOutlineInsideTheRing()
    {
        for (float at = 0; at < RingTrack.LENGTH; at += 0.5F)
            assertThat(RingGeometry.outline(RingTrack.x(at), RingTrack.z(at))).as("at %s", at).isEqualTo(RingTrack.REACH);
        assertThat(RingTrack.x(-1)).isEqualTo(RingTrack.x(RingTrack.LENGTH - 1));
    }

    @Test
    void track_barsKeepTheirSizeRoundCorners_andClearOfTheRing()
    {
        for (float from = 0; from < RingTrack.LENGTH; from += 0.5F)
        {
            var runs = RingTrack.runs(from, 48, 1.5F);
            float area = 0;
            for (var run : runs)
            {
                area += (run.x1() - run.x0()) * (run.z1() - run.z0());
                for (float x : new float[]{ run.x0(), run.x1() })
                    for (float z : new float[]{ run.z0(), run.z1() })
                        assertThat(RingGeometry.outline(x, z)).isLessThan(RingGeometry.INNER);
                for (var other : runs)
                    assertThat(run != other && run.x0() < other.x1() && other.x0() < run.x1() && run.z0() < other.z1() && other.z0() < run.z1()).as("overlap from %s", from).isFalse();
            }
            assertThat(area).isEqualTo(48 * 3F);
        }
    }

    @Test
    void pieces_showNoTwoFacesOnOnePlane()
    {
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            var boxes = RingGeometry.piece(piece);
            for (var one : boxes)
            {
                for (var other : boxes)
                {
                    if (one == other)
                        continue;
                    boolean overlap = one.x0() < other.x1() && other.x0() < one.x1() && one.z0() < other.z1() && other.z0() < one.z1();
                    assertThat(overlap && one.y0() == other.y0()).as("boxes of piece %s share a floor", piece).isFalse();
                }
            }
        }
    }
}
