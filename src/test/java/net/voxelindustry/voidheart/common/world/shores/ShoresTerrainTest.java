package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.*;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresTerrainTest
{
    private static final long[] SEEDS = { 0, 1, 42, -7_331_984_221L, 9_001_122_333L };

    @Test
    void everyWorld_hasItsPrecentorInTheMiddle_theSealedOneEast_andEachOfTheSixOnce()
    {
        for (long seed = 0; seed < 50; seed++)
        {
            var plan = ShoresPlan.of(seed);
            assertThat(plan.pilgrim(ShoresPlan.PRECENTOR_DOMINION)).isEqualTo(ShoresPilgrim.PRECENTOR);
            assertThat(plan.pilgrim(ShoresLanding.SEALED)).isEqualTo(ShoresPilgrim.SEALED);
            var seen = EnumSet.noneOf(ShoresPilgrim.class);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                assertThat(seen.add(plan.pilgrim(dominion))).as("seed %d dominion %d", seed, dominion).isTrue();
        }
    }

    @Test
    void theSeed_ordersTheSix()
    {
        var orders = new java.util.HashSet<String>();
        for (long seed = 0; seed < 20; seed++)
        {
            var plan = ShoresPlan.of(seed);
            var order = new StringBuilder();
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                order.append(plan.pilgrim(dominion).ordinal());
            orders.add(order.toString());
        }
        assertThat(orders).hasSizeGreaterThan(10);
    }

    @Test
    void everyLanding_andTheRiftsBesideIt_standOnTheStrand()
    {
        for (long seed : SEEDS)
        {
            for (int dominion = 0; dominion < ShoresLanding.SEALED; dominion++)
            {
                var landing = VoidShores.landing(dominion);
                assertThat(top(seed, landing.getX(), landing.getZ())).as("landing %d", dominion).isEqualTo(landing.getY() - 1);
                var columns = new java.util.HashSet<Integer>();
                for (int column = 0; column < VoidShores.RIFT_COLUMNS; column++)
                {
                    var rift = VoidShores.riftBeside(dominion, column);
                    assertThat(top(seed, rift.getX(), rift.getZ())).as("rift %d column %d", dominion, column).isEqualTo(rift.getY() - 1);
                    assertThat(rift.getX()).as("rift %d column %d", dominion, column).isNotEqualTo(landing.getX());
                    assertThat(columns.add(rift.getX())).as("rift %d column %d stands apart", dominion, column).isTrue();
                }
            }
        }
    }

    @Test
    void theTideZone_runsLevelTheWholeLengthOfTheCoast()
    {
        for (long seed : SEEDS)
        {
            for (int x = WEST; x < EAST; x++)
                assertThat(top(seed, x, -24)).as("seed %d x %d", seed, x).isEqualTo(STRAND_TOP);
        }
    }

    @Test
    void fromEveryLanding_theLandCanBeWalkedInlandToTheEscarpment()
    {
        for (long seed : SEEDS)
        {
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                int x = VoidShores.landing(dominion).getX();
                int previous = top(seed, x, -24);
                for (int inland = 25; inland < ESCARP_FOOT - 24; inland++)
                {
                    int top = top(seed, x, -inland);
                    assertThat(top).as("seed %d dominion %d inland %d", seed, dominion, inland).isNotEqualTo(NONE);
                    assertThat(Math.abs(top - previous)).as("seed %d dominion %d inland %d", seed, dominion, inland).isLessThanOrEqualTo(1);
                    previous = top;
                }
            }
        }
    }

    @Test
    void theEscarpment_risesInCliffsUnderTheHeadlands()
    {
        for (long seed : SEEDS)
        {
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                int x = VoidShores.landing(dominion).getX();
                int foot = top(seed, x, -(ESCARP_FOOT - 30));
                int crown = top(seed, x, -(ESCARP_TOP + 30));
                assertThat(crown - foot).as("seed %d dominion %d", seed, dominion).isGreaterThanOrEqualTo(24);
                assertThat(crown).isBetween(130, 150);
            }
        }
    }

    @Test
    void eachBorder_risesAsARidge_orSinksAsARavine_onlyInland()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 1; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                int border = WEST + dominion * VoidShores.DOMINION_WIDTH;
                int on = top(seed, border, -400);
                int beside = Math.max(top(seed, border - 60, -400), top(seed, border + 60, -400));
                int besideLow = Math.min(top(seed, border - 60, -400), top(seed, border + 60, -400));
                if (plan.borderWest(dominion) == ShoresPlan.Border.RIDGE)
                    assertThat(on).as("ridge %d", dominion).isGreaterThan(beside + 8);
                else
                    assertThat(on).as("ravine %d", dominion).isLessThan(besideLow - 6);
                assertThat(top(seed, border, -20)).isEqualTo(STRAND_TOP);
            }
        }
    }

    @Test
    void pastItsEnds_theCoastFraysIntoIslets_andThenNothing()
    {
        for (long seed : SEEDS)
        {
            int islets = 0;
            for (int x = EAST; x < EAST + FRAY; x += 2)
            {
                for (int inland = 0; inland < DEPTH; inland += 4)
                {
                    if (top(seed, x, -inland) != NONE)
                        islets++;
                }
            }
            assertThat(islets).as("seed %d", seed).isGreaterThan(200);
            for (int inland = -20; inland < DEPTH + 20; inland++)
            {
                assertThat(top(seed, EAST + FRAY + 1, -inland)).isEqualTo(NONE);
                assertThat(top(seed, WEST - FRAY - 1, -inland)).isEqualTo(NONE);
            }
            for (int x = WEST; x < EAST; x += 7)
            {
                assertThat(top(seed, x, 12)).as("the sea at x %d", x).isEqualTo(NONE);
                // The headland holds out further behind each citadel
                assertThat(top(seed, x, -(DEPTH + 60))).as("behind the headlands at x %d", x).isEqualTo(NONE);
            }
        }
    }

    @Test
    void theUnderside_isThinAtTheSurf_andThickUnderTheHeadlands()
    {
        for (long seed : SEEDS)
        {
            for (int x = WEST; x < EAST; x += 13)
            {
                for (int inland = -10; inland < DEPTH; inland += 9)
                {
                    int top = top(seed, x, -inland);
                    if (top == NONE)
                        continue;
                    int bottom = bottom(seed, x, -inland, top);
                    assertThat(bottom).isBetween(1, top);
                    if (inland - shoreline(x, seed) < 2)
                        assertThat(top - bottom).isLessThan(6);
                    if (inland > ESCARP_TOP + 20)
                        assertThat(top - bottom).isGreaterThan(40);
                }
            }
        }
    }

    @Test
    void theStrand_isBoneSand_glassedWhereTheSurfLicksIt_andAshInland()
    {
        for (long seed : SEEDS)
        {
            for (int x = WEST; x < EAST; x += 11)
            {
                int surf = (int) Math.ceil(shoreline(x, seed));
                assertThat(ground(seed, x, -surf, 0)).isEqualTo(Ground.BLACK_GLASS);
                assertThat(ground(seed, x, -(STRAND - 40), 0)).isEqualTo(Ground.BONE_SAND);
                assertThat(ground(seed, x, -(MUSTERS), 0)).isEqualTo(Ground.ASH);
                assertThat(ground(seed, x, -(STRAND - 40), 3)).as("no bare rock on the strand").isEqualTo(Ground.BONE_SAND);
                assertThat(ground(seed, x, -(MUSTERS), 3)).isEqualTo(Ground.ROCK);
            }
        }
    }
}
