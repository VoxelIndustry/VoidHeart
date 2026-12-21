package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresWrecksTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L };
    /** Clear blocks over a tread, as the stair rules ask of all but a flight's top one. */
    private static final int    HEADROOM = 3;
    private static final int[][] SIDES   = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    /** How many more seeds the counts alone are checked over, since a wreck short of its chests is rare. */
    private static final int    WIDE_SEEDS = 12;

    @Test
    void everyDominionHasSixToTenWrecksOfEveryKind()
    {
        forEachDominion(ShoresWrecksTest::assertWrecksOfEveryKind);
    }

    @Test
    void everyWreckHoldsItsChestsOverManySeeds()
    {
        for (int index = 0; index < WIDE_SEEDS; index++)
        {
            long seed = index * 0x9E37_79B9_7F4A_7C15L + 7;
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var wrecks = plan.wrecks(dominion);
                assertWrecksOfEveryKind(seed, plan, dominion, wrecks);
                for (var wreck : wrecks.wrecks())
                    assertThat(wreck.chests()).as("seed %d dominion %d %s", seed, dominion, wreck.kind()).hasSize(wreck.tide() ? 2 : 1);
            }
        }
    }

    private static void assertWrecksOfEveryKind(long seed, ShoresPlan plan, int dominion, ShoresWrecks wrecks)
    {
        var list = wrecks.wrecks();
        assertThat(list.size()).as("seed %d dominion %d", seed, dominion).isBetween(ShoresWrecks.LEAST, ShoresWrecks.MOST);
        var kinds = EnumSet.noneOf(ShoresWreck.Kind.class);
        list.forEach(wreck -> kinds.add(wreck.kind()));
        assertThat(kinds).as("seed %d dominion %d", seed, dominion).containsExactlyInAnyOrder(ShoresWreck.Kind.values());
        assertThat(list.stream().filter(ShoresWreck::tide).count()).as("seed %d dominion %d", seed, dominion).isGreaterThanOrEqualTo(ShoresWrecks.TIDE_LEAST);
    }

    @Test
    void wrecksKeepToTheStrandOfTheirDominion()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            int west = VoidShores.dominionWest(dominion);
            assertThat(wreck.minX()).as("seed %d dominion %d", seed, dominion).isGreaterThan(west);
            assertThat(wreck.maxX()).as("seed %d dominion %d", seed, dominion).isLessThan(west + VoidShores.DOMINION_WIDTH - 1);
            int[] foot = wreck.footprint();
            int southInland = -foot[3];
            int northInland = -foot[1];
            assertThat(southInland).isGreaterThanOrEqualTo(ShoresWrecks.SURF_CLEAR);
            assertThat(-wreck.minZ()).as("its ring stays on the strand").isLessThan(ShoresTerrain.STRAND);
            if (wreck.tide())
                assertThat(northInland).as("a tide wreck lies wholly in the tide zone").isLessThan(ShoresTerrain.TIDE);
            else
                assertThat(southInland).as("other wrecks lie behind it").isGreaterThanOrEqualTo(ShoresTerrain.TIDE);
        });
    }

    @Test
    void wrecksKeepClearOfTheLandingTheRoadAndEachOther()
    {
        forEachDominion((seed, plan, dominion, wrecks) ->
        {
            var landing = VoidShores.landing(dominion);
            int axis = plan.citadelX(dominion);
            var list = wrecks.wrecks();
            for (int index = 0; index < list.size(); index++)
            {
                var wreck = list.get(index);
                assertThat(wreck.maxX() < axis - ShoresWrecks.ROAD_CLEAR || wreck.minX() > axis + ShoresWrecks.ROAD_CLEAR)
                        .as("seed %d dominion %d: off the road", seed, dominion).isTrue();
                boolean byLanding = wreck.maxX() >= landing.getX() - ShoresWrecks.LANDING_CLEAR && wreck.minX() <= landing.getX() + ShoresWrecks.LANDING_CLEAR
                                    && wreck.maxZ() >= landing.getZ() - ShoresWrecks.LANDING_CLEAR
                                    && wreck.minZ() <= landing.getZ() + ShoresWrecks.LANDING_CLEAR;
                assertThat(byLanding).as("seed %d dominion %d: clear of the landing", seed, dominion).isFalse();
                for (int other = index + 1; other < list.size(); other++)
                {
                    var next = list.get(other);
                    boolean overlap = wreck.maxX() >= next.minX() && wreck.minX() <= next.maxX() && wreck.maxZ() >= next.minZ() && wreck.minZ() <= next.maxZ();
                    assertThat(overlap).as("seed %d dominion %d: wrecks %d and %d", seed, dominion, index, other).isFalse();
                }
            }
        });
    }

    @Test
    void nothingElseLevelsOrBuildsUnderAWreck()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
            {
                for (int x = wreck.minX(); x <= wreck.maxX(); x++)
                {
                    int land = ShoresTerrain.top(plan, x, z);
                    assertThat(land).as("seed %d at %d %d", seed, x, z).isNotEqualTo(NONE).isEqualTo(wreck.land(x, z));
                    assertThat(ShoresTerrain.surface(plan, x, z)).as("seed %d at %d %d", seed, x, z).isEqualTo(land);
                    for (var structure : plan.structures(dominion))
                    {
                        if (structure instanceof ShoresWrecks)
                            continue;
                        var span = structure.builtSpan(x, z);
                        // Only a mooring's chain passes over a wreck, high over it
                        if (structure instanceof ShoresMoorings && span != null)
                        {
                            var wreckSpan = wreck.span(x, z);
                            int top = Math.max(land, wreckSpan == null ? land : wreckSpan[1]);
                            assertThat(span[0]).as("seed %d at %d %d", seed, x, z).isGreaterThan(top + ShoresMooring.LAND_CLEAR - 1);
                        }
                        else
                            assertThat(span).as("seed %d at %d %d", seed, x, z).isNull();
                    }
                }
            }
        });
    }

    @Test
    void wrecksLieSunkInTheSandAndNeverOverTheVoid()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            boolean under = false;
            boolean over = false;
            for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
            {
                for (int x = wreck.minX(); x <= wreck.maxX(); x++)
                {
                    var span = wreck.span(x, z);
                    if (span == null)
                        continue;
                    int land = wreck.land(x, z);
                    assertThat(span[0]).as("seed %d at %d %d: under the land's underside", seed, x, z)
                            .isGreaterThanOrEqualTo(ShoresTerrain.bottom(seed, x, z, land));
                    under |= wreck.inFootprint(x, z) && span[0] < land;
                    over |= wreck.inFootprint(x, z) && span[1] > land + 1;
                }
            }
            assertThat(under).as("seed %d dominion %d: a %s sunk into the sand", seed, dominion, wreck.kind()).isTrue();
            assertThat(over).as("seed %d dominion %d: a %s standing out of it", seed, dominion, wreck.kind()).isTrue();
        });
    }

    @Test
    void tideWrecksHoldTwoChestsInTheTideZoneAndTheOthersOne()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            assertThat(wreck.chests()).as("seed %d dominion %d %s", seed, dominion, wreck.kind()).hasSize(wreck.tide() ? 2 : 1);
            for (int[] chest : wreck.chests())
            {
                assertThat((wreck.code(chest[0], chest[1], chest[2]) & ShoresWreck.CHEST)).isNotZero();
                assertThat(wreck.inFootprint(chest[0], chest[2])).isTrue();
                if (wreck.tide())
                    assertThat(-chest[2]).isLessThan(ShoresTerrain.TIDE);
            }
        });
    }

    @Test
    void everyChestCanBeReachedOnFootFromTheSand()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            var reached = walk(wreck);
            for (int[] chest : wreck.chests())
            {
                boolean open = false;
                for (int[] side : SIDES)
                    open |= reached.contains(key(chest[0] + side[0], chest[1], chest[2] + side[1]));
                assertThat(open).as("seed %d dominion %d: the %s's chest at %d %d %d", seed, dominion, wreck.kind(), chest[0], chest[1], chest[2]).isTrue();
            }
        });
    }

    @Test
    void stairsKeepTheAirOverThem()
    {
        forEachWreck((seed, plan, dominion, wreck) ->
        {
            for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
            {
                for (int x = wreck.minX(); x <= wreck.maxX(); x++)
                {
                    int land = wreck.land(x, z);
                    for (int y = land + 1; y <= wreck.maxY(); y++)
                    {
                        if (!wreck.isStair(wreck.code(x, y, z)))
                            continue;
                        for (int up = 1; up <= HEADROOM; up++)
                        {
                            int above = wreck.code(x, y + up, z);
                            assertThat(above == 0 || wreck.isStair(above) && up > 1)
                                    .as("seed %d dominion %d: the %s's stair at %d %d %d", seed, dominion, wreck.kind(), x, y, z).isTrue();
                        }
                    }
                }
            }
        });
    }

    @Test
    void wrecksAreLaidTheSameEveryTime()
    {
        var plan = ShoresPlan.of(SEEDS[1]);
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            var first = new ShoresWrecks(plan, dominion).wrecks();
            var second = new ShoresWrecks(plan, dominion).wrecks();
            assertThat(second).hasSameSizeAs(first);
            for (int index = 0; index < first.size(); index++)
            {
                var a = first.get(index);
                var b = second.get(index);
                assertThat(b.kind()).isEqualTo(a.kind());
                assertThat(b.footprint()).isEqualTo(a.footprint());
                for (int y = a.minY(); y <= a.maxY(); y++)
                {
                    for (int z = a.minZ(); z <= a.maxZ(); z++)
                    {
                        for (int x = a.minX(); x <= a.maxX(); x++)
                            assertThat(b.code(x, y, z)).isEqualTo(a.code(x, y, z));
                    }
                }
            }
        }
    }

    /** Every place feet stand that can be walked to from the edge of the wreck's box: level, up a block, or down up to three. */
    private static Set<Long> walk(ShoresWreck wreck)
    {
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
        {
            for (int x = wreck.minX(); x <= wreck.maxX(); x++)
            {
                if (x != wreck.minX() && x != wreck.maxX() && z != wreck.minZ() && z != wreck.maxZ())
                    continue;
                for (int y = wreck.minY() + 1; y < wreck.maxY(); y++)
                {
                    if (stands(wreck, x, y, z) && seen.add(key(x, y, z)))
                        queue.add(new int[] { x, y, z });
                }
            }
        }
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            for (int[] side : SIDES)
            {
                int x = at[0] + side[0];
                int z = at[2] + side[1];
                int y = at[1];
                if (!wreck.covers(x, z))
                    continue;
                for (int to : List.of(y, y + 1, y - 1, y - 2, y - 3))
                {
                    if (!stands(wreck, x, to, z))
                        continue;
                    boolean passes = to == y
                                     || to == y + 1 && !solid(wreck, at[0], y + 2, at[2])
                                     || to < y && clearDown(wreck, x, to + 2, y + 1, z);
                    if (passes && seen.add(key(x, to, z)))
                        queue.add(new int[] { x, to, z });
                    break;
                }
            }
        }
        return seen;
    }

    private static boolean clearDown(ShoresWreck wreck, int x, int from, int to, int z)
    {
        for (int y = from; y <= to; y++)
        {
            if (solid(wreck, x, y, z))
                return false;
        }
        return true;
    }

    private static boolean stands(ShoresWreck wreck, int x, int y, int z)
    {
        int under = wreck.code(x, y - 1, z);
        return solid(wreck, x, y - 1, z) && !wreck.isTall(under) && !solid(wreck, x, y, z) && !solid(wreck, x, y + 1, z);
    }

    private static boolean solid(ShoresWreck wreck, int x, int y, int z)
    {
        if (wreck.code(x, y, z) != 0)
            return true;
        int land = wreck.land(x, z);
        return land != NONE && y <= land;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    private interface DominionCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresWrecks wrecks);
    }

    private interface WreckCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresWreck wreck);
    }

    private static void forEachDominion(DominionCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                check.check(seed, plan, dominion, plan.wrecks(dominion));
        }
    }

    private static void forEachWreck(WreckCheck check)
    {
        forEachDominion((seed, plan, dominion, wrecks) -> wrecks.wrecks().forEach(wreck -> check.check(seed, plan, dominion, wreck)));
    }
}
