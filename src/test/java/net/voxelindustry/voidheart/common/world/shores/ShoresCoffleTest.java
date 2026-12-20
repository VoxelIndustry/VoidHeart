package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresCoffleTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L };
    private static final int    HEADROOM = 2;
    private static final double ALONG_STEP = 0.25;

    @Test
    void itWalksTheDroveRoadThenUpTheMustersRoadThroughTheGate()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = "seed " + seed + " dominion " + dominion + " road from mooring " + drove.mooring();
            var muster = plan.muster(dominion);
            var route = ShoresCoffle.route(muster, drove);
            int[] start = drove.walk().getFirst();
            assertThat(route.point(0)).as(as).containsExactly(start[0] + 0.5, start[1], start[2] + 0.5);
            for (int index = 1; index < route.size(); index++)
            {
                var from = route.point(index - 1);
                var to = route.point(index);
                assertThat(Math.hypot(to[0] - from[0], to[2] - from[2])).as(as + " at " + index).isBetween(0.99, Math.sqrt(2) + 1e-9);
                assertThat(Math.abs(to[1] - from[1])).as(as + ": a step at " + index).isLessThanOrEqualTo(1);
            }
            var end = route.point(route.size() - 1);
            assertThat(end[0]).as(as).isEqualTo(muster.axis() + 0.5);
            // Its last captive stands inside the gate once its head stops
            double rear = route.length() - ShoresCoffle.length(ShoresCoffle.CAPTIVES_MOST);
            assertThat(-route.at(rear)[2]).as(as + ": its rear at the end").isGreaterThan(ShoresMuster.CAMP_START);
        });
    }

    @Test
    void everyOneOfItWalksOnTheGroundWithRoomOverThem()
    {
        forEachDrove((seed, plan, dominion, drove) ->
        {
            String as = "seed " + seed + " dominion " + dominion + " road from mooring " + drove.mooring();
            var structures = plan.structures(dominion);
            var route = ShoresCoffle.route(plan.muster(dominion), drove);
            int captives = ShoresCoffle.CAPTIVES_MOST;
            var places = places(captives);
            for (double head = ShoresCoffle.length(captives); head <= route.length(); head += ALONG_STEP)
            {
                for (double[] place : places)
                {
                    var at = ShoresCoffle.place(plan, route, head, place[0], place[1]);
                    int x = (int) Math.floor(at[0]);
                    int z = (int) Math.floor(at[2]);
                    int feet = (int) at[1];
                    int ground = ShoresTerrain.surface(plan, x, z);
                    String where = as + " at " + x + "," + z + " with its head " + head + " along";
                    assertThat(ground).as(where + ": the ground under one of it").isBetween(feet - 2, feet);
                    for (int y = ground + 1; y <= ground + HEADROOM; y++)
                        assertThat(at(structures, plan, x, y, z).solid()).as(where + ": room over one of it").isFalse();
                }
            }
        });
    }

    @Test
    void itsDriversFlankItsLineAndOneWalksBehind()
    {
        for (int captives = 1; captives <= ShoresCoffle.CAPTIVES_MOST; captives++)
        {
            int drivers = ShoresCoffle.escort(captives);
            assertThat(drivers).isBetween(ShoresCoffle.ESCORT_LEAST, ShoresCoffle.ESCORT_MOST);
            double last = ShoresCoffle.captiveBehind(captives - 1);
            for (int driver = 0; driver < drivers - 1; driver++)
            {
                var place = ShoresCoffle.driver(driver, drivers, captives);
                assertThat(place[1]).isEqualTo(driver % 2 == 0 ? -1 : 1);
                assertThat(place[0]).isBetween(ShoresCoffle.LEAD, Math.max(ShoresCoffle.LEAD + ShoresCoffle.GAP, last));
            }
            var rear = ShoresCoffle.driver(drivers - 1, drivers, captives);
            assertThat(rear[1]).isZero();
            assertThat(rear[0]).isEqualTo(last + ShoresCoffle.REAR);
        }
    }

    @Test
    void itLeadsNoMoreThanItsWorldHasLeftNorThePensHaveRoomFor()
    {
        var random = new SplittableRandom(7);
        for (int draw = 0; draw < 200; draw++)
        {
            assertThat(ShoresCoffle.captives(random, 20, 20)).isBetween(ShoresCoffle.CAPTIVES_LEAST, ShoresCoffle.CAPTIVES_MOST);
            assertThat(ShoresCoffle.captives(random, 2, 20)).isLessThanOrEqualTo(2);
            assertThat(ShoresCoffle.captives(random, 20, 1)).isLessThanOrEqualTo(1);
            assertThat(ShoresCoffle.captives(random, 0, 20)).isZero();
            assertThat(ShoresCoffle.rest(random)).isBetween(ShoresCoffle.EVERY - ShoresCoffle.EVERY_JITTER, ShoresCoffle.EVERY + ShoresCoffle.EVERY_JITTER);
        }
    }

    @Test
    void itsHeadWaitsForStragglersAndStopsAtTheEnd()
    {
        assertThat(ShoresCoffle.advance(10, 20, 0)).isEqualTo(10 + ShoresCoffle.STEP);
        assertThat(ShoresCoffle.advance(10, 20, ShoresMarch.STRAGGLE + 0.1)).isEqualTo(10);
        assertThat(ShoresCoffle.advance(19.99, 20, 0)).isEqualTo(20);
        assertThat(ShoresCoffle.advance(20, 20, 0)).isEqualTo(20);
    }

    @Test
    void aSideStepTurnsWithTheWay()
    {
        var route = new ShoresCoffle.Route(List.of(new double[] { 0.5, 64, 0.5 }, new double[] { 0.5, 64, -0.5 }, new double[] { 0.5, 64, -1.5 },
                new double[] { 0.5, 64, -2.5 }, new double[] { 0.5, 64, -3.5 }));
        // Walking north, its right is east
        var right = route.at(2, 1);
        assertThat(right[0]).isCloseTo(1.5, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(right[2]).isCloseTo(-1.5, org.assertj.core.data.Offset.offset(1e-9));
    }

    /** How far behind its head and to which side each of a coffle walks: its herald, its captives and its drivers. */
    private static List<double[]> places(int captives)
    {
        var places = new ArrayList<double[]>();
        places.add(new double[] { 0, 0 });
        for (int captive = 0; captive < captives; captive++)
            places.add(new double[] { ShoresCoffle.captiveBehind(captive), 0 });
        int drivers = ShoresCoffle.escort(captives);
        for (int driver = 0; driver < drivers; driver++)
            places.add(ShoresCoffle.driver(driver, drivers, captives));
        return places;
    }

    private static ShoresBuild at(List<ShoresStructure> structures, ShoresPlan plan, int x, int y, int z)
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

    @FunctionalInterface
    private interface DroveCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresDroves.Drove drove);
    }

    private static void forEachDrove(DroveCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                for (var drove : plan.droves(dominion).droves())
                    check.check(seed, plan, dominion, drove);
            }
        }
    }
}
