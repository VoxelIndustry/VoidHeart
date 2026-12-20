package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresMooringsTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    /** A player's height in half blocks, rounded up. */
    private static final int PLAYER_HALVES = 4;
    private static final int HEADROOM = 3;

    @Test
    void everyDominionMoorsWorldsOfDifferentKindsAndTheSealedOneHoldsNone()
    {
        forEachDominion((seed, plan, dominion, moorings) ->
        {
            var list = moorings.moorings();
            if (dominion == ShoresLanding.SEALED)
            {
                assertThat(list).as("seed %d: the sealed dominion's", seed).hasSize(1);
                assertThat(list.getFirst().snapped()).isTrue();
                assertThat(list.getFirst().world()).isNull();
                return;
            }
            assertThat(list.size()).as("seed %d dominion %d", seed, dominion).isBetween(ShoresMoorings.LEAST, ShoresMoorings.MOST);
            var kinds = EnumSet.noneOf(ShoresWreck.Kind.class);
            for (var mooring : list)
            {
                assertThat(mooring.snapped()).isFalse();
                assertThat(kinds.add(mooring.world().kind())).as("seed %d dominion %d: one world of each kind", seed, dominion).isTrue();
            }
        });
    }

    @Test
    void mooringsKeepClearOfTheLandingTheRoadTheWrecksAndEachOther()
    {
        forEachDominion((seed, plan, dominion, moorings) ->
        {
            int west = VoidShores.dominionWest(dominion);
            int landing = VoidShores.landing(dominion).getX();
            int axis = plan.citadelX(dominion);
            var list = moorings.moorings();
            for (int index = 0; index < list.size(); index++)
            {
                var mooring = list.get(index);
                String as = "seed " + seed + " dominion " + dominion + " mooring at " + mooring.x();
                assertThat(Math.abs(mooring.x() - landing)).as(as).isGreaterThanOrEqualTo(ShoresMoorings.LANDING_CLEAR);
                assertThat(Math.abs(mooring.x() - axis)).as(as).isGreaterThanOrEqualTo(ShoresMoorings.ROAD_CLEAR);
                var world = mooring.world();
                if (world != null)
                {
                    assertThat(world.minX()).as(as).isGreaterThan(west);
                    assertThat(world.maxX()).as(as).isLessThan(west + VoidShores.DOMINION_WIDTH - 1);
                    for (var wreck : plan.wrecks(dominion).wrecks())
                        assertThat(wreck.maxZ() < world.minZ() || wreck.maxX() < world.minX() || wreck.minX() > world.maxX()).as(as).isTrue();
                }
                for (int other = index + 1; other < list.size(); other++)
                {
                    var next = list.get(other);
                    assertThat(Math.abs(next.x() - mooring.x())).as(as).isGreaterThanOrEqualTo(ShoresMoorings.APART);
                    if (world != null && next.world() != null)
                        assertThat(world.maxX() < next.world().minX() || next.world().maxX() < world.minX()).as(as).isTrue();
                }
            }
        });
    }

    @Test
    void nothingElseBuildsWhereAMooringStands()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            int low = mooring.x() - ShoresMooring.TOWER_HALF - 1;
            int high = mooring.x() + ShoresMooring.TOWER_HALF + 1;
            int north = -(mooring.south() + ShoresMooring.TOWER_LENGTH);
            int south = mooring.world() == null ? mooring.chain().lastZ() : mooring.world().maxZ();
            if (mooring.world() != null)
            {
                low = Math.min(low, mooring.world().minX());
                high = Math.max(high, mooring.world().maxX());
            }
            for (int z = north; z <= south; z++)
            {
                for (int x = low; x <= high; x++)
                {
                    var own = mooring.span(x, z);
                    if (own == null)
                        continue;
                    boolean chainOnly = !mooring.inTowerGround(x, z) && (mooring.world() == null || mooring.world().span(x, z) == null);
                    for (var structure : plan.structures(dominion))
                    {
                        if (structure instanceof ShoresMoorings)
                            continue;
                        var span = structure.builtSpan(x, z);
                        // Only the chain passes over a wreck, high over it
                        if (structure instanceof ShoresWrecks && chainOnly && span != null)
                            assertThat(own[0]).as("seed %d dominion %d at %d %d", seed, dominion, x, z).isGreaterThan(span[1] + ShoresMooring.LAND_CLEAR - 1);
                        // and over a drove road, with room for whoever walks it
                        else if (structure instanceof ShoresDroves && chainOnly && span != null)
                            assertThat(own[0]).as("seed %d dominion %d at %d %d", seed, dominion, x, z).isGreaterThan(span[1] + HEADROOM);
                        else
                            assertThat(span).as("seed %d dominion %d at %d %d", seed, dominion, x, z).isNull();
                    }
                }
            }
        });
    }

    @Test
    void theTowerStandsOnLevelledGroundAndItsStairClimbsToTheTop()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            for (int in = mooring.south() - ShoresMooring.APRON; in < mooring.south() + ShoresMooring.TOWER_LENGTH + ShoresMooring.APRON; in++)
            {
                for (int x = mooring.x() - ShoresMooring.TOWER_HALF - ShoresMooring.APRON; x <= mooring.x() + ShoresMooring.TOWER_HALF + ShoresMooring.APRON; x++)
                    assertThat(ShoresTerrain.surface(plan, x, -in)).as("seed %d at %d %d", seed, x, -in).isEqualTo(mooring.base());
            }
            // From the door, up only by stairs, to where the chain starts
            int doorZ = -(mooring.south() + ShoresMooring.TOWER_LENGTH);
            var reached = climb(mooring, mooring.x() - 1, mooring.floor(), doorZ);
            assertThat(reached).as("seed %d dominion %d: the tower at %d climbs to its top", seed, dominion, mooring.x())
                    .contains(key(mooring.x(), mooring.deck(), mooring.chain().firstZ()));
        });
    }

    @Test
    void theTowersStairsKeepTheAirOverThem()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            int south = -(mooring.south() + ShoresMooring.TOWER_LENGTH - 1);
            for (int z = south; z <= -mooring.south(); z++)
            {
                for (int x = mooring.x() - ShoresMooring.TOWER_HALF; x <= mooring.x() + ShoresMooring.TOWER_HALF; x++)
                {
                    for (int y = mooring.base(); y <= mooring.deck() + ShoresMooring.ROOF; y++)
                    {
                        var build = mooring.at(x, y, z);
                        if (build != ShoresBuild.STAIR && build != ShoresBuild.STAIR_SOUTH)
                            continue;
                        boolean top = false;
                        for (int[] side : SIDES)
                            top |= mooring.at(x + side[0], y, z + side[1]) == ShoresBuild.FLAGSTONE;
                        for (int up = 1; up <= (top ? HEADROOM - 1 : HEADROOM); up++)
                            assertThat(mooring.at(x, y + up, z).solid()).as("seed %d: over the stair at %d %d %d", seed, x, y, z).isFalse();
                    }
                }
            }
        });
    }

    @Test
    void theChainIsWalkedFromTheTowersTopToTheWorldsGroundInHalfBlockSteps()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            var chain = mooring.chain();
            String as = "seed " + seed + " dominion " + dominion + " mooring at " + mooring.x();
            assertThat(chain.x()).isEqualTo(mooring.x());
            assertThat(chain.halves(0)).as(as).isEqualTo(mooring.deck() * 2);
            if (!mooring.snapped())
            {
                assertThat(ShoresMooring.walkable(chain)).as(as).isTrue();
                int[] entry = mooring.world().entry();
                assertThat(chain.lastZ() + 1).as(as).isEqualTo(entry[2]);
                assertThat(chain.halves(chain.cells() - 1)).as(as).isEqualTo(entry[1] * 2);
                assertThat(mooring.world().standsAt(entry[0], entry[1], entry[2])).as(as).isTrue();
            }
            for (int cell = 0; cell < chain.cells(); cell++)
            {
                int z = chain.firstZ() + cell;
                int feet = chain.halves(cell);
                int plate = Math.floorDiv(feet - 1, 2);
                assertThat(chain.at(chain.x(), plate, z)).as(as + " cell " + cell).isNotNull();
                for (int y = plate + 1; y <= Math.floorDiv(feet + PLAYER_HALVES - 1, 2); y++)
                    assertThat(mooring.at(chain.x(), y, z).solid()).as(as + " over cell " + cell + " at " + y).isFalse();
            }
        });
    }

    @Test
    void theChainKeepsClearOfTheLandAndTheTide()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            var chain = mooring.chain();
            for (int cell = 3; cell < chain.cells(); cell++)
            {
                int z = chain.firstZ() + cell;
                for (int x = chain.x() - MooringChain.HALF_WIDTH; x <= chain.x() + MooringChain.HALF_WIDTH; x++)
                {
                    int land = ShoresTerrain.top(plan, x, z);
                    if (land == NONE)
                        continue;
                    assertThat(chain.bottom(cell)).as("seed %d at %d %d", seed, x, z)
                            .isGreaterThan(Math.max(land, (int) Math.ceil(ShoresTide.SURFACE)));
                }
            }
        });
    }

    @Test
    void aSnappedChainRunsOutPastTheSurfAndHangs()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var mooring = plan.moorings(ShoresLanding.SEALED).moorings().getFirst();
            var chain = mooring.chain();
            assertThat(ShoresTerrain.top(plan, chain.x(), chain.lastZ())).as("seed %d: it ends over the sea", seed).isEqualTo(NONE);
            assertThat(chain.halves(chain.cells() - 1)).isLessThan(chain.halves(0) - 2 * 8);
        }
    }

    @Test
    void everyChestAndCreatureOfAWorldCanBeWalkedToFromTheChain()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            var world = mooring.world();
            if (world == null)
                return;
            String as = "seed " + seed + " dominion " + dominion + " " + world.kind() + " at " + mooring.x();
            var reach = world.reach();
            assertThat(world.chests()).as(as).hasSize(ShoresMooring.CHESTS);
            for (int[] chest : world.chests())
            {
                boolean open = false;
                for (int[] side : SIDES)
                    open |= world.reached(reach, chest[0] + side[0], chest[1], chest[2] + side[1]);
                assertThat(open).as(as + " chest at %d %d %d", chest[0], chest[1], chest[2]).isTrue();
            }
            assertThat(mooring.stands()).as(as).isNotEmpty();
            for (var stand : mooring.stands())
            {
                assertThat(stand.kind()).isEqualTo(world.kind());
                assertThat(world.reached(reach, stand.x(), stand.y(), stand.z())).as(as + " creature at %d %d %d", stand.x(), stand.y(), stand.z()).isTrue();
                assertThat(world.solidAt(stand.x(), stand.y() + 2, stand.z())).as(as).isFalse();
            }
        });
    }

    @Test
    void aWorldHangsItsUndersideUnderIt()
    {
        forEachMooring((seed, plan, dominion, mooring) ->
        {
            var world = mooring.world();
            if (world == null)
                return;
            int ground = world.entry()[1] - 1;
            int deepest = Integer.MAX_VALUE;
            for (int z = world.minZ(); z <= world.maxZ(); z++)
            {
                for (int x = world.minX(); x <= world.maxX(); x++)
                {
                    var span = world.span(x, z);
                    if (span != null && world.code(x, ground, z) != 0)
                        deepest = Math.min(deepest, span[0]);
                }
            }
            assertThat(ground - deepest).as("seed %d dominion %d %s", seed, dominion, world.kind()).isGreaterThanOrEqualTo(10);
        });
    }

    @Test
    void mooringsAreLaidTheSameEveryTime()
    {
        var plan = ShoresPlan.of(SEEDS[2]);
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            var first = new ShoresMoorings(plan, dominion).moorings();
            var second = new ShoresMoorings(plan, dominion).moorings();
            assertThat(second).hasSameSizeAs(first);
            for (int index = 0; index < first.size(); index++)
            {
                var a = first.get(index);
                var b = second.get(index);
                assertThat(b.x()).isEqualTo(a.x());
                assertThat(b.chain().cells()).isEqualTo(a.chain().cells());
                for (int cell = 0; cell < a.chain().cells(); cell++)
                    assertThat(b.chain().halves(cell)).isEqualTo(a.chain().halves(cell));
                assertThat(b.stands()).isEqualTo(a.stands());
                if (a.world() != null)
                    assertThat(b.world().chests()).usingRecursiveComparison().isEqualTo(a.world().chests());
            }
        }
    }

    /** Every place feet can stand in the tower walking from a place, stepping up only onto stairs, or dropping a block. */
    static Set<Long> climb(ShoresMooring mooring, int x, int y, int z)
    {
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        seen.add(key(x, y, z));
        queue.add(new int[] { x, y, z });
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            for (int[] side : SIDES)
            {
                int nx = at[0] + side[0];
                int nz = at[2] + side[1];
                if (Math.abs(nx - mooring.x()) > ShoresMooring.TOWER_HALF + 1 || -nz < mooring.south() - 3
                    || -nz > mooring.south() + ShoresMooring.TOWER_LENGTH)
                    continue;
                for (int to : new int[] { at[1], at[1] + 1, at[1] - 1 })
                {
                    if (!stands(mooring, nx, to, nz))
                        continue;
                    var under = mooring.at(nx, to - 1, nz);
                    boolean up = to > at[1];
                    if (up && (under != ShoresBuild.STAIR && under != ShoresBuild.STAIR_SOUTH && under != ShoresBuild.CHAIN || solid(mooring, at[0], at[1] + 2, at[2])))
                        continue;
                    if (seen.add(key(nx, to, nz)))
                        queue.add(new int[] { nx, to, nz });
                    break;
                }
            }
        }
        return seen;
    }

    private static boolean stands(ShoresMooring mooring, int x, int y, int z)
    {
        return solid(mooring, x, y - 1, z) && !solid(mooring, x, y, z) && !solid(mooring, x, y + 1, z);
    }

    private static boolean solid(ShoresMooring mooring, int x, int y, int z)
    {
        var build = mooring.at(x, y, z);
        if (build == ShoresBuild.CHAIN)
        {
            // A plate in the low half of its block is stood on from the block over it
            var piece = mooring.chain().at(x, y, z);
            return !piece.shape().low() || y < mooring.deck();
        }
        if (build != ShoresBuild.EMPTY)
            return build.solid();
        return y <= mooring.base();
    }

    static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    private interface DominionCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresMoorings moorings);
    }

    private interface MooringCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresMooring mooring);
    }

    private static void forEachDominion(DominionCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                check.check(seed, plan, dominion, plan.moorings(dominion));
        }
    }

    private static void forEachMooring(MooringCheck check)
    {
        forEachDominion((seed, plan, dominion, moorings) -> moorings.moorings().forEach(mooring -> check.check(seed, plan, dominion, mooring)));
    }
}
