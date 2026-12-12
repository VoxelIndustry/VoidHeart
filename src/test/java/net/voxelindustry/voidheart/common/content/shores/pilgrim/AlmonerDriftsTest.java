package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AlmonerDriftsTest
{
    /**
     * How far from bare open floor any drift may lie at the most, so a player in one is always a few steps from safe ground; a little more than a heap is
     * wide, as a heap against a slab or the dais has its bare ground there, which isn't open floor.
     */
    private static final double TO_BARE  = AlmonerDrifts.WIDEST + 1.2;
    /** How many of a drift's cells must touch two others of it, so they lie in heaps rather than speckles. */
    private static final double COHESIVE = 0.8;
    /** How much of the open floor the drifts cover at its last runes, at the least and the most. */
    private static final double LEAST    = 0.25;
    private static final double MOST     = 0.6;
    private static final int    LAST     = PilgrimRunes.RUNES - 1;

    @Test
    void heapsLieApartAndNeverMeet()
    {
        assertThat(AlmonerDrifts.SPACING).isGreaterThan(2 * AlmonerDrifts.WIDEST);
        var floor = ShoresPlan.of(42).citadel(1).hallFloor();
        var heaps = AlmonerDrifts.heaps(floor, 9);
        assertThat(heaps).hasSizeGreaterThan(4);
        for (int a = 0; a < heaps.size(); a++)
            for (int b = a + 1; b < heaps.size(); b++)
                assertThat(Math.hypot(heaps.get(a).x() - heaps.get(b).x(), heaps.get(a).z() - heaps.get(b).z())).isGreaterThanOrEqualTo(AlmonerDrifts.SPACING);
        assertThat(heaps).allMatch(heap -> heap.from() >= 1 && heap.from() <= AlmonerDrifts.STARTS);
    }

    @Test
    void aHeapStartsAtItsRuneAndGrowsToItsWidest()
    {
        var heap = new AlmonerDrifts.Heap(0, 0, 3);
        assertThat(AlmonerDrifts.radius(heap, 2)).isZero();
        assertThat(AlmonerDrifts.radius(heap, 3)).isEqualTo(AlmonerDrifts.FIRST);
        assertThat(AlmonerDrifts.radius(heap, 5)).isGreaterThan(AlmonerDrifts.radius(heap, 4));
        assertThat(AlmonerDrifts.radius(heap, 40)).isEqualTo(AlmonerDrifts.WIDEST);
    }

    @Test
    void aDriftOnlyDeepensAndNeverHeapsPastItsDepths()
    {
        var floor = ShoresPlan.of(42).citadel(1).hallFloor();
        var heaps = AlmonerDrifts.heaps(floor, 9);
        for (int[] cell : floor)
        {
            int last = 0;
            for (int broken = 0; broken <= LAST; broken++)
            {
                int depth = AlmonerDrifts.depth(heaps, cell[0], cell[1], broken, 9);
                assertThat(depth).as("cell %d,%d at %d runes", cell[0], cell[1], broken).isGreaterThanOrEqualTo(last).isBetween(0, AlmonerDrifts.DEPTHS);
                last = depth;
            }
            assertThat(AlmonerDrifts.depth(heaps, cell[0], cell[1], 0, 9)).isZero();
        }
        var lying = AlmonerDrifts.lying(floor, heaps, LAST, 9);
        assertThat(lying).anyMatch(cell -> cell.depth() == AlmonerDrifts.DEPTHS);
        for (int i = 1; i < lying.size(); i++)
            assertThat(lying.get(i).depth()).isLessThanOrEqualTo(lying.get(i - 1).depth());
    }

    @Test
    void theDriftsSpreadWithEachRuneAndLeaveBareStoneNearEveryHeap()
    {
        for (long seed : new long[] { 42, 7, 1234 })
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var floor = plan.citadel(dominion).hallFloor();
                var heaps = AlmonerDrifts.heaps(floor, seed ^ dominion);
                int last = 0;
                for (int broken = 1; broken <= LAST; broken++)
                {
                    int covered = AlmonerDrifts.lying(floor, heaps, broken, seed).size();
                    assertThat(covered).as("seed %d dominion %d rune %d", seed, dominion, broken).isGreaterThanOrEqualTo(last);
                    last = covered;
                }
                assertThat(AlmonerDrifts.lying(floor, heaps, 1, seed)).as("seed %d dominion %d", seed, dominion).isNotEmpty();

                var lying = AlmonerDrifts.lying(floor, heaps, LAST, seed);
                assertThat(lying.size() / (double) floor.size()).as("seed %d dominion %d", seed, dominion).isBetween(LEAST, MOST);
                Set<Long> drift = new HashSet<>();
                for (var cell : lying)
                    drift.add(key(cell.x(), cell.z()));
                List<int[]> bare = floor.stream().filter(cell -> !drift.contains(key(cell[0], cell[1]))).toList();
                int cohesive = 0;
                for (var cell : lying)
                {
                    double nearest = Double.MAX_VALUE;
                    for (int[] open : bare)
                        nearest = Math.min(nearest, Math.hypot(open[0] - cell.x(), open[1] - cell.z()));
                    assertThat(nearest).as("seed %d dominion %d cell %d,%d", seed, dominion, cell.x(), cell.z()).isLessThanOrEqualTo(TO_BARE);
                    int touching = 0;
                    for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                        if (drift.contains(key(cell.x() + step[0], cell.z() + step[1])))
                            touching++;
                    if (touching >= 2)
                        cohesive++;
                }
                assertThat(cohesive).as("seed %d dominion %d", seed, dominion).isGreaterThanOrEqualTo((int) (lying.size() * COHESIVE));
            }
        }
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 ^ (z & 0xFFFFFFFFL);
    }
}
