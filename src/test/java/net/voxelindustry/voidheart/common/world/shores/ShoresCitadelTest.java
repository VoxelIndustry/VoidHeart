package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresCitadelTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    private static final int    DIMENSION_TOP = 256;
    /** Clear blocks over a tread, as the stair rules ask. */
    private static final int    HEADROOM = 3;

    @Test
    void citadelsStandWithinTheirDominions()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                int middle = VoidShores.dominionWest(dominion) + VoidShores.DOMINION_WIDTH / 2;
                var citadel = plan.citadel(dominion);
                assertThat(Math.abs(citadel.axis() - middle)).as("seed %d dominion %d", seed, dominion).isLessThanOrEqualTo(ShoresPlan.CITADEL_SHIFT);
                assertThat(ShoresTerrain.dominionNear(citadel.axis() - ShoresCitadel.HALF)).isEqualTo(dominion);
                assertThat(ShoresTerrain.dominionNear(citadel.axis() + ShoresCitadel.HALF)).isEqualTo(dominion);
            }
        }
    }

    @Test
    void citadelsStandOnTheHeadlandAndFitUnderTheSky()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                assertThat(citadel.forecourt()).as("seed %d dominion %d", seed, dominion)
                        .isBetween(ShoresTerrain.ESCARP_FOOT, ShoresTerrain.ESCARP_TOP + 40);
                assertThat(citadel.level() + ShoresCitadel.ABOVE).isLessThanOrEqualTo(DIMENSION_TOP);
                // Every corner of the plinth stands on land, the headland holding out behind it
                for (int u : new int[] { -ShoresCitadel.PLINTH, ShoresCitadel.PLINTH })
                {
                    for (int v : new int[] { 0, ShoresCitadel.LENGTH - 2 })
                    {
                        assertThat(ShoresTerrain.top(plan, citadel.axis() + u, -(citadel.forecourt() + v)))
                                .as("seed %d dominion %d corner %d,%d", seed, dominion, u, v).isNotEqualTo(ShoresTerrain.NONE);
                    }
                }
            }
        }
    }

    @Test
    void thePrecentorsCitadelIsTheGrandOne()
    {
        var plan = ShoresPlan.of(42);
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            assertThat(plan.citadel(dominion).grand()).isEqualTo(dominion == ShoresPlan.PRECENTOR_DOMINION);
    }

    @Test
    void theWayClimbsOnlyByStairs()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                for (int inland = ShoresCitadel.WAY_START + 1; inland <= citadel.forecourt(); inland++)
                {
                    int rise = citadel.floorAt(inland) - citadel.floorAt(inland - 1);
                    assertThat(rise).as("seed %d dominion %d at %d", seed, dominion, inland).isBetween(0, 1);
                    if (rise == 1 && inland < citadel.forecourt())
                    {
                        for (int u = -ShoresCitadel.PAVED_HALF; u <= ShoresCitadel.PAVED_HALF; u++)
                        {
                            assertThat(citadel.at(citadel.axis() + u, citadel.floorAt(inland) - 1, -inland, land(plan, citadel.axis() + u, inland)))
                                    .as("seed %d dominion %d step at %d,%d", seed, dominion, u, inland).isEqualTo(ShoresBuild.STAIR);
                        }
                    }
                }
                assertThat(citadel.floorAt(citadel.forecourt() - 1)).as("the way's top meets the forecourt").isEqualTo(citadel.level());
                assertThat(citadel.gates()).isNotEmpty();
            }
        }
    }

    /**
     * Walks every paved lane from the way's start, over the forecourt and through the gate, up the hall and the dais to stand before the throne: a block
     * up only by a stair, never a drop, never a wall, and always room overhead.
     */
    @Test
    void theWayCanBeWalkedToTheThrone()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var before = citadel.beforeThrone();
                for (int u = -ShoresCitadel.PAVED_HALF; u <= ShoresCitadel.PAVED_HALF; u++)
                {
                    int x = citadel.axis() + u;
                    int feet = citadel.floorAt(ShoresCitadel.WAY_START);
                    for (int inland = ShoresCitadel.WAY_START; inland <= -before[2]; inland++)
                    {
                        String where = "seed " + seed + " dominion " + dominion + " lane " + u + " at " + inland;
                        int ground = groundUnder(plan, citadel, x, inland, feet + 1);
                        int next = ground + 1;
                        assertThat(next - feet).as(where).isBetween(0, 1);
                        if (next > feet)
                            assertThat(citadel.at(x, ground, -inland, land(plan, x, inland))).as(where + " climbs by a stair").isEqualTo(ShoresBuild.STAIR);
                        for (int y = next; y < next + HEADROOM; y++)
                            assertThat(solid(plan, citadel, x, y, inland)).as(where + " headroom at " + y).isFalse();
                        feet = next;
                    }
                    if (u == 0)
                        assertThat(feet).as("seed %d dominion %d stands before the throne", seed, dominion).isEqualTo(before[1]);
                }
            }
        }
    }

    @Test
    void someRunesBleed()
    {
        var citadel = ShoresPlan.of(42).citadel(2);
        int bled = 0;
        int ends = 0;
        for (int u = -ShoresCitadel.HALF; u <= ShoresCitadel.HALF; u++)
        {
            for (int v = 0; v < ShoresCitadel.LENGTH; v++)
            {
                for (int h = 0; h < 20; h++)
                {
                    var build = citadel.at(citadel.axis() + u, citadel.level() + h, -(citadel.forecourt() + v), 0);
                    if (build == ShoresBuild.BLED)
                        bled++;
                    if (build == ShoresBuild.BLED_END)
                        ends++;
                }
            }
        }
        assertThat(ends).as("runs of black blood under some runes").isGreaterThan(2);
        assertThat(bled).isGreaterThanOrEqualTo(ends / 2);
    }

    private static int land(ShoresPlan plan, int x, int inland)
    {
        return ShoresTerrain.top(plan, x, -inland);
    }

    private static boolean solid(ShoresPlan plan, ShoresCitadel citadel, int x, int y, int inland)
    {
        var span = citadel.builtSpan(x, -inland);
        var build = span == null || y < span[0] || y > span[1] ? ShoresBuild.EMPTY : citadel.at(x, y, -inland, land(plan, x, inland));
        if (build != ShoresBuild.EMPTY)
            return build.solid();
        return y <= ShoresTerrain.surface(plan, x, -inland);
    }

    /** The highest solid block at or under a height. */
    private static int groundUnder(ShoresPlan plan, ShoresCitadel citadel, int x, int inland, int from)
    {
        for (int y = from; y > 0; y--)
        {
            if (solid(plan, citadel, x, y, inland))
                return y;
        }
        return 0;
    }

    @Test
    void throneSightLooksOutFromTheSpiresFaceOverTheHall()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var eye = citadel.eye();
                assertThat(citadel.at(eye[0], eye[1], eye[2], 0)).as("seed %d dominion %d eye", seed, dominion).isIn(ShoresBuild.AIR, ShoresBuild.EMPTY);
                assertThat(citadel.at(eye[0], eye[1], eye[2] - 1, 0)).as("seed %d dominion %d spire behind the eye", seed, dominion)
                        .isEqualTo(ShoresBuild.ASHLAR);
                // Nothing of the citadel stands seaward of it at its height, so the light goes out clear
                for (int z = eye[2] + 1; z <= -citadel.forecourt(); z++)
                    assertThat(citadel.at(eye[0], eye[1], z, 0)).as("seed %d dominion %d clear at %d", seed, dominion, z)
                            .isIn(ShoresBuild.AIR, ShoresBuild.EMPTY);
            }
        }
    }
}
