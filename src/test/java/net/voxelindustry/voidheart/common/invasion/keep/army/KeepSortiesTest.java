package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KeepSortiesTest
{
    private static final int KEEP_X = 1000;
    private static final int KEEP_Z = -2000;

    @Test
    void noSortieLeavesBeforeTheArmaments()
    {
        assertThat(KeepSorties.sallies(KeepStage.CURTAIN)).isFalse();
        assertThat(KeepSorties.sallies(KeepStage.ARMAMENT)).isTrue();
        assertThat(KeepSorties.muster(KeepStage.CURTAIN).troops()).isEmpty();
        assertThat(KeepSorties.muster(KeepStage.ARMAMENT).ram()).isTrue();
        assertThat(KeepSorties.muster(KeepStage.CITY).ram()).isTrue();
        assertThat(KeepSorties.muster(KeepStage.HANGAR).troops().size()).isGreaterThan(KeepSorties.muster(KeepStage.CITY).troops().size());
    }

    @Test
    void theReachGrowsWithTheStages()
    {
        int last = 0;
        for (var stage : KeepStage.values())
        {
            assertThat(KeepSorties.reach(stage)).isGreaterThan(last);
            last = KeepSorties.reach(stage);
        }
    }

    @Test
    void itGoesForTheNearestOneOutsideTheWallsWithinReach()
    {
        var inside = new int[] { KEEP_X + 10, KEEP_Z };
        var near = new int[] { KEEP_X + 60, KEEP_Z };
        var far = new int[] { KEEP_X, KEEP_Z + 90 };
        var beyond = new int[] { KEEP_X + 160, KEEP_Z };
        assertThat(KeepSorties.choose(KEEP_X, KEEP_Z, KeepStage.CITY, List.of(inside, far, near, beyond))).isSameAs(near);
        assertThat(KeepSorties.choose(KEEP_X, KEEP_Z, KeepStage.ARMAMENT, List.of(inside, beyond))).isNull();
        assertThat(KeepSorties.choose(KEEP_X, KEEP_Z, KeepStage.HANGAR, List.of(beyond))).isSameAs(beyond);
    }

    @Test
    void itSetsOutOnlyOnceNoticedAndRested()
    {
        long now = 100_000;
        assertThat(KeepSorties.due(now, 0, -1)).isFalse();
        assertThat(KeepSorties.due(now, 0, now - 10)).isFalse();
        assertThat(KeepSorties.due(now, 0, now - KeepBalance.SORTIE_NOTICE)).isTrue();
        assertThat(KeepSorties.due(now, now - 20, now - KeepBalance.SORTIE_NOTICE)).isFalse();
    }

    @Test
    void theWayLeavesByTheGateAndGoesRoundTheFortressOnEveryTurn()
    {
        for (long seed = 0; seed < 16; seed++)
        {
            var keep = KeepPlan.of(seed);
            for (var target : targets())
            {
                var plan = KeepSorties.plan(keep, KEEP_X, KEEP_Z, target);
                assertThat(plan.out().getLast()).isEqualTo(target);
                assertThat(plan.home().getLast()).isEqualTo(plan.muster());

                var way = new ArrayList<int[]>();
                way.add(plan.muster());
                way.addAll(plan.out());
                checkWay(keep, way, seed, target);

                var back = new ArrayList<int[]>();
                back.add(target);
                back.addAll(plan.home());
                checkWay(keep, back, seed, target);
            }
        }
    }

    private static void checkWay(KeepPlan keep, List<int[]> way, long seed, int[] target)
    {
        for (int i = 1; i < way.size(); i++)
        {
            var from = way.get(i - 1);
            var to = way.get(i);
            double step = Math.hypot(to[0] - from[0], to[1] - from[1]);
            assertThat(step).as("seed %d toward %d %d", seed, target[0], target[1]).isLessThanOrEqualTo(KeepBalance.SORTIE_STEP + 1);
            for (int t = 0; t <= 8; t++)
            {
                int x = (int) Math.round(from[0] + (to[0] - from[0]) * t / 8D) - KEEP_X;
                int z = (int) Math.round(from[1] + (to[1] - from[1]) * t / 8D) - KEEP_Z;
                var local = KeepPlan.turned(x, z, -keep.turns() & 3);
                // Out through the gate and along the causeway, and the last steps onto whoever it goes for, wherever they stand
                if (local[0] == 0 && local[1] <= KeepPlan.OUTSIDE || Math.hypot(x + KEEP_X - target[0], z + KEEP_Z - target[1]) <= KeepBalance.SORTIE_STEP)
                    continue;
                assertThat(blocked(keep, x, z)).as("seed %d toward %d %d crosses the fortress at %d %d", seed, target[0], target[1], x, z).isFalse();
            }
        }
    }

    private static boolean blocked(KeepPlan keep, int x, int z)
    {
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int y = -8; y < 64; y++)
                {
                    int code = keep.code(x + dx, y, z + dz);
                    if (code == 0)
                        continue;
                    var kind = KeepBlock.of(code);
                    if (kind != KeepBlock.AIR && kind != KeepBlock.FOUNDATION)
                        return true;
                }
            }
        }
        return false;
    }

    private static List<int[]> targets()
    {
        var targets = new ArrayList<int[]>();
        for (int angle = 0; angle < 360; angle += 15)
        {
            for (int distance : new int[] { 55, 75, 120 })
            {
                double radians = Math.toRadians(angle);
                targets.add(new int[] { KEEP_X + (int) Math.round(Math.cos(radians) * distance), KEEP_Z + (int) Math.round(Math.sin(radians) * distance) });
            }
        }
        return targets;
    }

    @Test
    void aKeepWaitsOnItsLastSortieWhileAnyOfItIsOutLoadedOrNot()
    {
        long now = 100_000;
        assertThat(KeepSorties.lastIsOver(now, now - 10, 0)).isTrue();
        assertThat(KeepSorties.lastIsOver(now, now - KeepBalance.SORTIE_EVERY, 2)).isFalse();
        assertThat(KeepSorties.lastIsOver(now, now - KeepBalance.SORTIE_LASTS, 2)).isTrue();
        assertThat(KeepSorties.overdue(now, now - KeepBalance.SORTIE_LASTS + 1)).isFalse();
        assertThat(KeepBalance.SORTIE_LASTS).as("a sortie marches and fights before it is taken back")
                .isGreaterThan(KeepBalance.SORTIE_MARCH + KeepBalance.SORTIE_FIGHT);
    }
}
