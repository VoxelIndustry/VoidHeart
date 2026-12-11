package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ShoresMarchTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L };
    private static final int    HEADROOM = 3;

    @Test
    void theColumnFormsOnTheDrillYardsRoad()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var yard = muster.terraces().getLast();
            double head = ShoresMarch.formingHead(muster);
            for (int member = 0; member < ShoresArmy.WAVE; member++)
            {
                var place = ShoresMarch.place(muster, member, head);
                assertThat(-place[2]).as("member %d, seed %d", member, seed).isBetween((double) yard.south(), (double) yard.north());
                assertThat(place[1]).isEqualTo(yard.level());
            }
        });
    }

    /** Walks the whole column down the road from the yard to the road's end and checks every place it stands on. */
    @Test
    void everyPlaceOnTheMarchLiesOnTheRoadWithRoomOverIt()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var world = new ShoresArmyTest.World(plan, muster.dominion());
            for (int head = ShoresMarch.formingHead(muster); head >= ShoresMuster.ROAD_START; head--)
            {
                for (int member = 0; member < ShoresArmy.WAVE; member++)
                {
                    var place = ShoresMarch.place(muster, member, head);
                    int x = (int) Math.floor(place[0]);
                    int y = (int) place[1];
                    int inland = -(int) Math.floor(place[2]);
                    assertThat(Math.abs(x - muster.axis())).isLessThanOrEqualTo(ShoresMuster.ROAD_HALF);
                    assertThat(world.solid(x, y - 1, inland)).as("floor under member %d at %d, %d, %d, seed %d", member, x, y, inland, seed).isTrue();
                    for (int up = 0; up < HEADROOM; up++)
                        assertThat(world.solid(x, y + up, inland)).as("room %d over member %d at %d, %d, %d, seed %d", up, member, x, y, inland, seed)
                                .isFalse();
                }
            }
        });
    }

    /** Between two depths where the road climbs, a place stands on the step of the block that holds it, not on the one beside it. */
    @Test
    void aPlaceBetweenDepthsStandsOnTheBlockHoldingIt()
    {
        int[] rises = { 0 };
        forEachMuster((seed, plan, muster) ->
        {
            var world = new ShoresArmyTest.World(plan, muster.dominion());
            for (int depth = ShoresMuster.ROAD_START + 1; depth <= ShoresMarch.formingHead(muster); depth++)
            {
                if (!muster.rises(depth))
                    continue;
                rises[0]++;
                for (double past : new double[] { 0.25, 0.5, 0.75 })
                {
                    var place = ShoresMarch.place(muster, 0, depth - 1 + past);
                    int x = (int) Math.floor(place[0]);
                    int y = (int) place[1];
                    int inland = -(int) Math.floor(place[2]);
                    assertThat(inland).isEqualTo(depth);
                    assertThat(world.solid(x, y - 1, inland)).as("step under %.2f past depth %d, seed %d", past, depth - 1, seed).isTrue();
                    for (int up = 0; up < HEADROOM; up++)
                        assertThat(world.solid(x, y + up, inland)).as("room %d over %.2f past depth %d, seed %d", up, past, depth - 1, seed).isFalse();
                }
            }
        });
        assertThat(rises[0]).as("steps on the roads").isPositive();
    }

    @Test
    void theHeadStopsOutsideTheGateAndClearOfTheTide()
    {
        assertThat(ShoresMarch.headStop(300, 0)).isEqualTo(ShoresMuster.CAMP_START - ShoresMarch.OUT_OF_GATE);
        assertThat(ShoresMarch.headStop(70, 0)).isEqualTo(70);
        assertThat(ShoresMarch.headStop(10, 0)).isEqualTo(ShoresMuster.ROAD_START);
        assertThat(ShoresMarch.headStop(10, ShoresTide.REACH)).isEqualTo(ShoresTide.REACH + ShoresMarch.KEEP_CLEAR);
        assertThat(ShoresMarch.headStop(10, 20)).isEqualTo(ShoresMuster.ROAD_START);
    }

    @Test
    void theHeadWaitsForStragglers()
    {
        assertThat(ShoresMarch.advance(100, 50, ShoresMarch.STRAGGLE + 1)).isEqualTo(100);
        assertThat(ShoresMarch.advance(100, 50, 0)).isCloseTo(100 - ShoresMarch.STEP, within(1e-9));
        assertThat(ShoresMarch.advance(50 + ShoresMarch.STEP / 2, 50, 0)).isEqualTo(50);
        // A stop that moved inland, as the tide rose, draws the head back
        assertThat(ShoresMarch.advance(40, 43, 0)).isCloseTo(40 + ShoresMarch.STEP, within(1e-9));
    }

    @Test
    void theWaveSpreadsRoundTheSightingClearOfTheTide()
    {
        double line = ShoresTide.REACH;
        for (int member = 0; member < ShoresArmy.WAVE; member++)
        {
            var low = ShoresMarch.spread(member, ShoresArmy.WAVE, 100, 60, 0);
            assertThat(Math.hypot(low[0] - 100, low[1] - 60)).isBetween(ShoresMarch.SPREAD_NEAR - 1e-9, ShoresMarch.SPREAD_NEAR + 2 * ShoresMarch.SPREAD_STEP + 1e-9);
            var high = ShoresMarch.spread(member, ShoresArmy.WAVE, 100, 20, line);
            assertThat(high[1]).isGreaterThanOrEqualTo(line + ShoresMarch.KEEP_CLEAR);
            assertThat(ShoresMarch.nearTide(high[1], line)).isFalse();
        }
        assertThat(ShoresMarch.nearTide(20, line)).isTrue();
        assertThat(ShoresMarch.nearTide(20, 0)).isFalse();
    }

    @Test
    void aMusterAnswersOnlyOutsideItsCamp()
    {
        var muster = ShoresPlan.of(SEEDS[0]).muster(0);
        int axis = muster.axis();
        assertThat(ShoresMarch.answers(muster, axis, 30)).as("on the strand").isTrue();
        assertThat(ShoresMarch.answers(muster, axis, ShoresMuster.CAMP_START + 20)).as("in the camp").isFalse();
        assertThat(ShoresMarch.answers(muster, axis + ShoresMuster.CAMP_HALF + 20, ShoresMuster.CAMP_START + 20)).as("beside its wall").isTrue();
        assertThat(ShoresMarch.answers(muster, axis, ShoresMuster.CAMP_END + 10)).as("on the way").isFalse();
    }

    @Test
    void aHeraldsCallInsideTheCampStopsTheColumnNearestThemOnTheRoad()
    {
        forEachMuster((seed, plan, muster) ->
        {
            int axis = muster.axis();
            int forming = ShoresMarch.formingHead(muster);
            // Just inside the gate, the column comes down the road almost to it
            double inside = ShoresMarch.headStop(muster, axis + 12, ShoresMuster.CAMP_START + 8, 0);
            assertThat(inside).isEqualTo(ShoresMuster.CAMP_START + 8);
            // In the gate's passage, it stops short of it, inside the walls
            assertThat(ShoresMarch.headStop(muster, axis, ShoresMuster.CAMP_START, 0)).isEqualTo(ShoresMuster.CAMP_START + ShoresMarch.IN_GATE);
            // On the drill yard north of where it forms, it does not march at all
            assertThat(ShoresMarch.headStop(muster, axis + 20, ShoresMuster.CAMP_END - 2, 0)).isEqualTo(forming);
            // Outside, as for its throne
            assertThat(ShoresMarch.headStop(muster, axis, 60, 0)).isEqualTo(ShoresMarch.headStop(60, 0));
            assertThat(ShoresMarch.inCamp(muster, axis + ShoresMuster.CAMP_HALF + 1, ShoresMuster.CAMP_START + 8)).isFalse();
        });
        assertThat(ShoresMarch.heeds(ShoresMuster.CAMP_START + 30)).isTrue();
        assertThat(ShoresMarch.heeds(30)).isTrue();
        assertThat(ShoresMarch.heeds(ShoresMuster.CAMP_END + 1)).isFalse();
    }

    private interface MusterCheck
    {
        void check(long seed, ShoresPlan plan, ShoresMuster muster);
    }

    private static void forEachMuster(MusterCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var muster = plan.muster(dominion);
                if (muster != null)
                    check.check(seed, plan, muster);
            }
        }
    }
}
