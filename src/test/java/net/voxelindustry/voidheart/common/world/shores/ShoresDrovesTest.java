package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresDrovesTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    private static final int HEADROOM = 3;

    @Test
    void everyWorldMooredInAPilgrimsDominionHasARoadAndPeopleToSend()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var droves = plan.droves(dominion);
                String as = "seed " + seed + " dominion " + dominion;
                if (dominion == ShoresLanding.SEALED)
                {
                    assertThat(droves.droves()).as(as).isEmpty();
                    continue;
                }
                var moorings = plan.moorings(dominion).moorings();
                assertThat(droves.droves()).as(as).hasSize(moorings.size());
                for (var drove : droves.droves())
                {
                    assertThat(moorings.get(drove.mooring()).snapped()).as(as).isFalse();
                    assertThat(drove.people()).as(as).isBetween(ShoresDroves.PEOPLE_LEAST, ShoresDroves.PEOPLE_MOST);
                }
            }
        }
    }

    @Test
    void aRoadRunsFromTheTowersDoorToTheMustersRoadBeforeItsGate()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            var mooring = plan.moorings(dominion).moorings().get(drove.mooring());
            var muster = plan.muster(dominion);
            String as = as(seed, dominion, drove);
            int[] door = mooring.door();
            int[] first = drove.walk().getFirst();
            assertThat(first).as(as + ": its first step, past the apron before the door").containsExactly(door[0], mooring.floor(), door[2] - 1 - ShoresMooring.APRON);
            int[] last = drove.walk().getLast();
            assertThat(last[0]).as(as).isEqualTo(muster.axis() + drove.side() * ShoresDroves.JOIN_U);
            assertThat(last[1]).as(as).isEqualTo(muster.floorAt(drove.join()));
            assertThat(drove.join()).as(as).isBetween(ShoresDroves.JOIN_FURTHEST, ShoresDroves.JOIN_NEAREST);
            assertThat(Integer.signum(mooring.x() - muster.axis())).as(as).isEqualTo(drove.side());
        });
    }

    @Test
    void aRoadIsWalkedInStepsOfABlockOnItsOwnTrackWithRoomOverIt()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = as(seed, dominion, drove);
            var structures = plan.structures(dominion);
            int[] last = null;
            for (int[] step : drove.walk())
            {
                if (last != null)
                {
                    assertThat(Math.max(Math.abs(step[0] - last[0]), Math.abs(step[2] - last[2]))).as(as + " at " + step[0] + "," + step[2]).isEqualTo(1);
                    assertThat(Math.abs(step[1] - last[1])).as(as + ": a step up or down at " + step[0] + "," + step[2]).isLessThanOrEqualTo(1);
                    // A diagonal step doesn't squeeze between two corners standing in its way
                    if (step[0] != last[0] && step[2] != last[2])
                    {
                        int high = Math.max(step[1], last[1]);
                        for (int[] corner : new int[][] { { step[0], last[2] }, { last[0], step[2] } })
                        {
                            assertThat(ShoresTerrain.surface(plan, corner[0], corner[1])).as(as + ": a corner at " + corner[0] + "," + corner[1]).isLessThan(high);
                            for (int y = high; y < high + HEADROOM; y++)
                                assertThat(at(structures, plan, corner[0], y, corner[1]).solid()).as(as + ": a corner at " + corner[0] + "," + corner[1]).isFalse();
                        }
                    }
                }
                // Over the ground nothing stands for a while, though a mooring's chain may pass high over it
                assertThat(ShoresTerrain.surface(plan, step[0], step[2])).as(as + ": the ground at " + step[0] + "," + step[2]).isEqualTo(step[1] - 1);
                assertThat(at(structures, plan, step[0], step[1] - 1, step[2])).as(as + ": the track at " + step[0] + "," + step[2])
                        .isEqualTo(ShoresBuild.TRACK);
                for (int h = 0; h < HEADROOM; h++)
                    assertThat(at(structures, plan, step[0], step[1] + h, step[2]).solid()).as(as + ": room over " + step[0] + "," + step[2]).isFalse();
                last = step;
            }
        });
    }

    @Test
    void aRoadsEndStepsLevelOntoTheMustersRoad()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = as(seed, dominion, drove);
            var muster = plan.muster(dominion);
            var structures = plan.structures(dominion);
            int feet = drove.walk().getLast()[1];
            int z = drove.walk().getLast()[2];
            for (int u = ShoresDroves.JOIN_U - 1; u >= 0; u--)
            {
                int x = muster.axis() + drove.side() * u;
                assertThat(ShoresTerrain.writtenTop(plan, x, z)).as(as + " across the road at " + u).isEqualTo(feet - 1);
                for (int h = 0; h < HEADROOM; h++)
                    assertThat(at(structures, plan, x, feet + h, z).solid()).as(as + ": room across the road at " + u).isFalse();
            }
        });
    }

    @Test
    void aRoadKeepsOutOfTheTideAndOffWhatElseThePilgrimsBuilt()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = as(seed, dominion, drove);
            var droves = plan.droves(dominion);
            for (int[] step : drove.walk())
                assertThat(-step[2]).as(as).isGreaterThanOrEqualTo(ShoresDroves.SEA_EDGE);
            // Every column the roads level or build on, no other work stands on
            var mooring = plan.moorings(dominion).moorings().get(drove.mooring());
            for (int[] step : drove.walk())
            {
                for (int dz = -ShoresDroves.CLEAR; dz <= ShoresDroves.CLEAR; dz++)
                {
                    for (int dx = -ShoresDroves.CLEAR; dx <= ShoresDroves.CLEAR; dx++)
                    {
                        int x = step[0] + dx;
                        int z = step[2] + dz;
                        int land = ShoresTerrain.top(plan, x, z);
                        if (land == ShoresTerrain.NONE)
                            continue;
                        int before = land;
                        for (var structure : plan.levelling(dominion))
                        {
                            if (structure != droves)
                                before = structure.groundTop(x, z, before);
                        }
                        boolean touched = droves.groundTop(x, z, before) != before || droves.builtSpan(x, z) != null;
                        if (!touched)
                            continue;
                        assertThat(mooring.inTower(x, z)).as(as + " at " + x + "," + z).isFalse();
                        for (var other : plan.structures(dominion))
                        {
                            if (other == droves || other instanceof ShoresMoorings)
                                continue;
                            assertThat(other.builtSpan(x, z)).as(as + ": " + other.getClass().getSimpleName() + " stands at " + x + "," + z).isNull();
                        }
                        for (var other : plan.moorings(dominion).moorings())
                        {
                            if (other != mooring)
                                assertThat(other.span(x, z) == null && !other.inTowerGround(x, z)).as(as + " at " + x + "," + z).isTrue();
                        }
                    }
                }
            }
        });
    }

    @Test
    void cairnsStandAboutEveryTwentyFourBlocks()
    {
        int[] length = { 0 };
        int[] cairns = { 0 };
        forEachDrove((seed, plan, dominion, drove) ->
        {
            length[0] += drove.walk().size();
            cairns[0] += drove.cairns().size();
        });
        assertThat(length[0] / (double) cairns[0]).as("blocks of road a cairn").isBetween(ShoresDroves.CAIRN_EVERY - 4.0, ShoresDroves.CAIRN_EVERY + 6.0);
    }

    @Test
    void cairnsStandBesideTheRoadTallEnoughToHideAPlayer()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = as(seed, dominion, drove);
            var droves = plan.droves(dominion);
            for (int[] cairn : drove.cairns())
            {
                int tallest = 0;
                for (int ox = 0; ox <= 1; ox++)
                {
                    for (int oz = 0; oz <= 1; oz++)
                    {
                        int x = cairn[0] + ox;
                        int z = cairn[2] + oz;
                        assertThat(droves.onTrack(x, z)).as(as).isFalse();
                        assertThat(ShoresTerrain.surface(plan, x, z)).as(as + ": a cairn's ground").isEqualTo(cairn[1] - 1);
                        var span = droves.builtSpan(x, z);
                        assertThat(span).as(as).isNotNull();
                        assertThat(span[0]).as(as).isEqualTo(cairn[1]);
                        tallest = Math.max(tallest, span[1] - span[0] + 1);
                    }
                }
                assertThat(tallest).as(as).isEqualTo(ShoresDroves.CAIRN_HEIGHT);
            }
        });
    }

    @Test
    void roadsAreLaidTheSameEveryTime()
    {
        var plan = ShoresPlan.of(SEEDS[1]);
        var levelling = plan.levelling(2);
        var first = plan.droves(2).droves();
        // Laid over what comes before the roads in the levelling, as the plan lays them
        int roads = 0;
        while (!(levelling.get(roads) instanceof ShoresDroves))
            roads++;
        var again = new ShoresDroves(plan, 2, levelling.subList(0, roads)).droves();
        assertThat(again).hasSize(first.size());
        for (int index = 0; index < first.size(); index++)
        {
            assertThat(again.get(index).walk()).containsExactlyElementsOf(first.get(index).walk());
            assertThat(again.get(index).people()).isEqualTo(first.get(index).people());
        }
    }

    private static ShoresBuild at(java.util.List<ShoresStructure> structures, ShoresPlan plan, int x, int y, int z)
    {
        int land = ShoresTerrain.top(plan, x, z);
        for (var structure : structures)
        {
            var build = structure.at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        return ShoresBuild.EMPTY;
    }

    private static String as(long seed, int dominion, ShoresDroves.Drove drove)
    {
        return "seed " + seed + " dominion " + dominion + " road from mooring " + drove.mooring();
    }

    @FunctionalInterface
    private interface DroveCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresDroves.Drove drove);
    }

    private static void forEachDrove(DroveCheck check)
    {
        var seen = new HashSet<Long>();
        for (long seed : SEEDS)
        {
            if (!seen.add(seed))
                continue;
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                for (var drove : plan.droves(dominion).droves())
                    check.check(seed, plan, dominion, drove);
            }
        }
    }
}
