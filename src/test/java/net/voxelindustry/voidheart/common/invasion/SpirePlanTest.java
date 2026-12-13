package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpirePlanTest
{
    private static List<List<RibPlan.Block>> ribs(long seed, float yaw)
    {
        var ribs = new ArrayList<List<RibPlan.Block>>();
        for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
            ribs.add(RibPlan.rib(rib, yaw, seed));
        return ribs;
    }

    private static List<int[]> tips(List<List<RibPlan.Block>> ribs)
    {
        var tips = new ArrayList<int[]>();
        for (var rib : ribs)
        {
            var tip = rib.getLast();
            tips.add(new int[] { tip.dx(), tip.dy(), tip.dz() });
        }
        return tips;
    }

    @Test
    void itGrowsInOnePieceFromTheTips()
    {
        for (long seed = 0; seed < 40; seed++)
        {
            float yaw = seed * 17 % 180;
            var ribs = ribs(seed, yaw);
            var tips = tips(ribs);
            var keys = SpirePlan.ribKeys(ribs);
            var spire = SpirePlan.plan(tips, keys, yaw);
            assertThat(spire).isNotEmpty();
            var reached = new HashSet<Long>(keys);
            for (var block : spire)
            {
                boolean touches = false;
                for (int dx = -1; dx <= 1 && !touches; dx++)
                    for (int dy = -1; dy <= 1 && !touches; dy++)
                        for (int dz = -1; dz <= 1 && !touches; dz++)
                            touches = reached.contains(SpirePlan.key(block.dx() + dx, block.dy() + dy, block.dz() + dz));
                assertThat(touches).as("block %s of seed %d grows out of nothing", block, seed).isTrue();
                reached.add(SpirePlan.key(block.dx(), block.dy(), block.dz()));
            }
        }
    }

    @Test
    void itNeverLaysOverARibOrTheTear()
    {
        for (long seed = 0; seed < 40; seed++)
        {
            var ribs = ribs(seed, 30);
            var keys = SpirePlan.ribKeys(ribs);
            int half = (int) Math.ceil(InvasionBalance.TEAR_WIDTH_LAST / 2);
            var spire = SpirePlan.plan(tips(ribs), keys, 30);
            var seen = new HashSet<Long>();
            for (var block : spire)
            {
                long key = SpirePlan.key(block.dx(), block.dy(), block.dz());
                assertThat(keys).doesNotContain(key);
                assertThat(seen.add(key)).isTrue();
                boolean inTear = block.dy() <= SpirePlan.tearTop() && Math.abs(block.dx()) <= half && Math.abs(block.dz()) <= half;
                assertThat(inTear).isFalse();
            }
        }
    }

    @Test
    void itRisesHighOverTheRibsWithHornsInTheTearsPlane()
    {
        var ribs = ribs(5, 0);
        var tips = tips(ribs);
        int top = tips.stream().mapToInt(tip -> tip[1]).max().orElseThrow();
        var spire = SpirePlan.plan(tips, SpirePlan.ribKeys(ribs), 0);
        int highest = spire.stream().mapToInt(RibPlan.Block::dy).max().orElseThrow();
        assertThat(highest).isGreaterThanOrEqualTo(top + 10);
        // Facing south, the tear's plane runs east and west: the horns stand out that way, not north or south
        int widest = spire.stream().filter(block -> block.dy() > top + 5).mapToInt(block -> Math.abs(block.dx())).max().orElseThrow();
        int deepest = spire.stream().filter(block -> block.dy() > top + 5).mapToInt(block -> Math.abs(block.dz())).max().orElseThrow();
        assertThat(widest).isGreaterThanOrEqualTo(3);
        assertThat(deepest).isLessThanOrEqualTo(1);
    }

    @Test
    void noRibsNoSpire()
    {
        assertThat(SpirePlan.plan(List.of(), new HashSet<>(), 0)).isEmpty();
    }
}
