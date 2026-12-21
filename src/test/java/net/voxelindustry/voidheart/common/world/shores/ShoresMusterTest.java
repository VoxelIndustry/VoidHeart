package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresMusterTest
{
    private static final long[] SEEDS    = { 1, 42, 1234567, -987654321L };
    /** Clear blocks over a tread, as the stair rules ask. */
    private static final int    HEADROOM = 3;

    @Test
    void everyDominionButTheSealedOneHasAMuster()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var muster = plan.muster(dominion);
                if (dominion == ShoresLanding.SEALED)
                {
                    assertThat(muster).as("the sealed dominion has no army").isNull();
                    continue;
                }
                assertThat(muster).isNotNull();
                int reach = ShoresMuster.CAMP_HALF + ShoresMuster.CAMP_BLEND;
                assertThat(ShoresTerrain.dominionNear(muster.axis() - reach)).as("seed %d dominion %d", seed, dominion).isEqualTo(dominion);
                assertThat(ShoresTerrain.dominionNear(muster.axis() + reach)).as("seed %d dominion %d", seed, dominion).isEqualTo(dominion);
                assertThat(muster.axis()).isEqualTo(plan.citadel(dominion).axis());
            }
        }
    }

    @Test
    void whoeverReadsTheLandmarksCannotMoveThem()
    {
        var muster = ShoresPlan.of(42).muster(0);
        int kiln = muster.kilns().getFirst()[0];
        int pit = muster.pits().getFirst()[0];
        int barrack = muster.barracks().getFirst()[0];

        muster.kilns().getFirst()[0] += 100;
        muster.pits().getFirst()[0] += 100;
        muster.barracks().getFirst()[0] += 100;

        assertThat(muster.kilns().getFirst()[0]).isEqualTo(kiln);
        assertThat(muster.pits().getFirst()[0]).isEqualTo(pit);
        assertThat(muster.barracks().getFirst()[0]).isEqualTo(barrack);
    }

    @Test
    void theCampStepsUpByTerracesToTheWay()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var terraces = muster.terraces();
            assertThat(terraces.getFirst().south()).isEqualTo(ShoresMuster.CAMP_START);
            assertThat(terraces.getLast().north()).isEqualTo(ShoresMuster.CAMP_END - 1);
            assertThat(terraces.getLast().level()).as("the drill yard meets the way's first step")
                    .isEqualTo(plan.citadel(muster.dominion()).floorAt(ShoresCitadel.WAY_START));
            for (int index = 1; index < terraces.size(); index++)
            {
                var terrace = terraces.get(index);
                var below = terraces.get(index - 1);
                assertThat(terrace.south()).isEqualTo(below.north() + 1);
                assertThat(terrace.level() - below.level()).as("seed %d dominion %d terrace %d", seed, muster.dominion(), index)
                        .isBetween(0, ShoresMuster.MAX_RISE);
                assertThat(terrace.north() - terrace.south() + 1).isGreaterThanOrEqualTo(ShoresMuster.TERRACE_LEAST);
            }
            assertThat(muster.lots()).hasSize((terraces.size() - 1) * 2);
        });
    }

    @Test
    void theRoadClimbsOnlyByStairs()
    {
        forEachMuster((seed, plan, muster) ->
        {
            for (int inland = ShoresMuster.ROAD_START + 1; inland < ShoresMuster.CAMP_END; inland++)
            {
                int rise = muster.floorAt(inland) - muster.floorAt(inland - 1);
                assertThat(rise).as("seed %d dominion %d at %d", seed, muster.dominion(), inland).isBetween(0, 1);
                if (rise == 1)
                {
                    for (int u = -ShoresMuster.ROAD_HALF; u <= ShoresMuster.ROAD_HALF; u++)
                    {
                        int x = muster.axis() + u;
                        assertThat(muster.at(x, muster.floorAt(inland) - 1, -inland, land(plan, x, inland)))
                                .as("seed %d dominion %d step at %d,%d", seed, muster.dominion(), u, inland).isEqualTo(ShoresBuild.STAIR);
                    }
                }
            }
            assertThat(muster.floorAt(ShoresMuster.CAMP_END - 1)).isEqualTo(plan.citadel(muster.dominion()).floorAt(ShoresCitadel.WAY_START));
        });
    }

    /**
     * Walks every paved lane from where the road ends at the tide, through the camp's gate and up its terraces and the drill yard, onto the way under its
     * first gate: a block up only by a stair, never a drop, never a wall, and always room overhead.
     */
    @Test
    void theRoadCanBeWalkedFromTheSeaToTheWay()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var world = new World(plan, muster.dominion());
            for (int u = -ShoresMuster.ROAD_HALF; u <= ShoresMuster.ROAD_HALF; u++)
            {
                int x = muster.axis() + u;
                int feet = muster.floorAt(ShoresMuster.ROAD_START);
                for (int inland = ShoresMuster.ROAD_START; inland <= ShoresCitadel.WAY_START + ShoresCitadel.GATE_DEPTH; inland++)
                {
                    String where = "seed " + seed + " dominion " + muster.dominion() + " lane " + u + " at " + inland;
                    int ground = world.groundUnder(x, inland, feet + 1);
                    int next = ground + 1;
                    assertThat(next - feet).as(where).isBetween(0, 1);
                    if (next > feet)
                        assertThat(world.build(x, ground, inland)).as(where + " climbs by a stair").isEqualTo(ShoresBuild.STAIR);
                    for (int y = next; y < next + HEADROOM; y++)
                        assertThat(world.solid(x, y, inland)).as(where + " headroom at " + y).isFalse();
                    feet = next;
                }
            }
        });
    }

    /**
     * Every kiln's hearth, every pen's floor and every barrack's floor can be walked to from the camp's gate and back, climbing only by stairs.
     */
    @Test
    void everyKilnPenAndBarrackCanBeWalkedToAndLeft()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var world = new World(plan, muster.dominion());
            var walk = new Walk(world, muster);
            int[] gate = { muster.axis(), muster.floorAt(ShoresMuster.CAMP_START), ShoresMuster.CAMP_START };
            var there = walk.reach(gate, false);
            var back = walk.reach(gate, true);
            var places = new ArrayList<int[]>();
            // Beside each kiln's crucible, on its mouth's side
            for (var kiln : muster.kilns())
                places.add(new int[] { kiln[0] - 2 * Integer.signum(kiln[0] - muster.axis()), kiln[1], kiln[2] });
            places.addAll(muster.pits());
            places.addAll(muster.barracks());
            assertThat(muster.kilns()).hasSize(ShoresMuster.KILNS);
            assertThat(muster.pits()).isNotEmpty();
            assertThat(muster.barracks()).isNotEmpty();
            for (var place : places)
            {
                String where = "seed " + seed + " dominion " + muster.dominion() + " place " + place[0] + "," + place[1] + "," + place[2];
                int key = walk.key(place[0], place[1], -place[2]);
                assertThat(key).as(where + " lies in the walked area").isNotNegative();
                assertThat(there[key]).as(where + " can be walked to").isTrue();
                assertThat(back[key]).as(where + " can be walked back from").isTrue();
            }
        });
    }

    /** Both ends of every carrier's round and every stoker's post before its kiln can be walked to from the camp's gate and back. */
    @Test
    void everyCarriersRoundAndStokersPostCanBeWalkedToAndLeft()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var army = plan.army(muster.dominion());
            var world = new World(plan, muster.dominion());
            var walk = new Walk(world, muster);
            int[] gate = { muster.axis(), muster.floorAt(ShoresMuster.CAMP_START), ShoresMuster.CAMP_START };
            var there = walk.reach(gate, false);
            var back = walk.reach(gate, true);
            var places = new ArrayList<int[]>();
            for (var carry : army.carries())
            {
                places.add(new int[] { carry.store().x(), carry.store().y(), carry.store().z() });
                places.add(new int[] { carry.kilnX(), carry.kilnY(), carry.kilnZ() });
            }
            for (var post : army.posts())
                if (post.kind() == ShoresArmy.Kind.STOKER)
                    places.add(new int[] { post.x(), post.y(), post.z() });
            assertThat(army.carries()).isNotEmpty();
            for (var place : places)
            {
                String where = "seed " + seed + " dominion " + muster.dominion() + " place " + place[0] + "," + place[1] + "," + place[2];
                int key = walk.key(place[0], place[1], -place[2]);
                assertThat(key).as(where + " lies in the walked area").isNotNegative();
                assertThat(there[key]).as(where + " can be walked to").isTrue();
                assertThat(back[key]).as(where + " can be walked back from").isTrue();
            }
        });
    }

    @Test
    void kilnsStandOnBareHearthsUnderTheirChimneys()
    {
        forEachMuster((seed, plan, muster) ->
        {
            var world = new World(plan, muster.dominion());
            List<int[]> kilns = muster.kilns();
            for (var kiln : kilns)
            {
                int inland = -kiln[2];
                assertThat(world.build(kiln[0], kiln[1] - 1, inland)).as("the hearth is bare rock").isEqualTo(ShoresBuild.FILL);
                assertThat(world.build(kiln[0], kiln[1], inland)).as("the crucible stands on it").isEqualTo(ShoresBuild.KILN);
                assertThat(world.solid(kiln[0] + 1, kiln[1], inland)).isFalse();
                assertThat(world.solid(kiln[0], kiln[1] + 2, inland)).isFalse();
                for (int y = kiln[1] + 1; y < kiln[1] + ShoresMuster.HIGH; y++)
                    assertThat(world.solid(kiln[0], y, inland)).as("the kiln is open over its hearth up its chimney, at " + y).isFalse();
                assertThat(world.solid(kiln[0] + 1, kiln[1] + ShoresMuster.KILN_HEIGHT - 1, inland)).as("its chimney stands round its flue").isTrue();
            }
            for (int first = 0; first < kilns.size(); first++)
                for (int second = first + 1; second < kilns.size(); second++)
                    assertThat(Math.abs(kilns.get(first)[0] - kilns.get(second)[0]) + Math.abs(kilns.get(first)[2] - kilns.get(second)[2]))
                            .as("seed %d dominion %d kilns apart", seed, muster.dominion()).isGreaterThan(ShoresMuster.KILN_YARD);
        });
    }

    @Test
    void someRunesBleed()
    {
        var muster = ShoresPlan.of(42).muster(2);
        int ends = 0;
        for (int u = -ShoresMuster.CAMP_HALF; u <= ShoresMuster.CAMP_HALF; u++)
        {
            for (int inland = ShoresMuster.CAMP_START; inland < ShoresMuster.CAMP_END; inland++)
            {
                int level = muster.levelAt(inland);
                for (int h = -ShoresMuster.LOW; h < ShoresMuster.HIGH; h++)
                    if (muster.at(muster.axis() + u, level + h, -inland, level) == ShoresBuild.BLED_END)
                        ends++;
            }
        }
        assertThat(ends).isGreaterThan(5);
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

    private static int land(ShoresPlan plan, int x, int inland)
    {
        return ShoresTerrain.top(plan, x, -inland);
    }

    /** The blocks of one dominion as the generator writes them, solid or not, with what the pilgrims built over its graded land. */
    private static final class World
    {
        private final ShoresPlan plan;
        private final List<ShoresStructure> structures;

        World(ShoresPlan plan, int dominion)
        {
            this.plan = plan;
            this.structures = plan.structures(dominion);
        }

        ShoresBuild build(int x, int y, int inland)
        {
            return build(x, y, inland, land(plan, x, inland));
        }

        ShoresBuild build(int x, int y, int inland, int land)
        {
            for (var structure : structures)
            {
                var span = structure.builtSpan(x, -inland);
                if (span == null || y < span[0] || y > span[1])
                    continue;
                var build = structure.at(x, y, -inland, land);
                if (build != ShoresBuild.EMPTY)
                    return build;
            }
            return ShoresBuild.EMPTY;
        }

        boolean solid(int x, int y, int inland)
        {
            var build = build(x, y, inland);
            if (build != ShoresBuild.EMPTY)
                return build.solid();
            return y <= ShoresTerrain.surface(plan, x, -inland);
        }

        int groundUnder(int x, int inland, int from)
        {
            for (int y = from; y > 0; y--)
            {
                if (solid(x, y, inland))
                    return y;
            }
            return 0;
        }
    }

    /**
     * Where feet can stand over the camp and how they can move between those places: level, down a block, or up a block onto a stair facing the way they
     * go, always with room for a player.
     */
    private static final class Walk
    {
        private static final int[][] MOVES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        private static final int     BELOW = 14;
        private static final int     ABOVE = 18;

        private final int     west;
        private final int     south;
        private final int     width;
        private final int     depth;
        private final int     low;
        private final int     height;
        private final byte[]  solid;
        private final byte[]  stair;

        Walk(World world, ShoresMuster muster)
        {
            west = muster.axis() - ShoresMuster.CAMP_HALF - 2;
            south = ShoresMuster.CAMP_START - 8;
            width = 2 * ShoresMuster.CAMP_HALF + 5;
            depth = ShoresCitadel.WAY_START + 4 - south;
            low = muster.terraces().getFirst().level() - BELOW;
            height = muster.terraces().getLast().level() + ABOVE - low;
            solid = new byte[width * depth * height];
            stair = new byte[width * depth * height];
            for (int dx = 0; dx < width; dx++)
            {
                for (int dz = 0; dz < depth; dz++)
                {
                    int x = west + dx;
                    int inland = south + dz;
                    int land = land(world.plan, x, inland);
                    int top = ShoresTerrain.surface(world.plan, x, -inland);
                    for (int dy = 0; dy < height; dy++)
                    {
                        int index = (dy * depth + dz) * width + dx;
                        var build = world.build(x, low + dy, inland, land);
                        solid[index] = (byte) ((build != ShoresBuild.EMPTY ? build.solid() : low + dy <= top) ? 1 : 0);
                        stair[index] = (byte) (build == ShoresBuild.STAIR ? 1 : build == ShoresBuild.STAIR_SOUTH ? 2 : 0);
                    }
                }
            }
        }

        /** The index of a place where feet stand, or -1 off the walked area. */
        int key(int x, int y, int inland)
        {
            int dx = x - west;
            int dz = inland - south;
            int dy = y - low;
            if (dx < 0 || dx >= width || dz < 0 || dz >= depth || dy < 1 || dy >= height - 2)
                return -1;
            return (dy * depth + dz) * width + dx;
        }

        private boolean solidAt(int dx, int dy, int dz)
        {
            return solid[(dy * depth + dz) * width + dx] != 0;
        }

        private boolean stands(int dx, int dy, int dz)
        {
            return dx >= 0 && dx < width && dz >= 0 && dz < depth && dy >= 1 && dy < height - 2
                   && solidAt(dx, dy - 1, dz) && !solidAt(dx, dy, dz) && !solidAt(dx, dy + 1, dz);
        }

        /** Whether feet can move from one place to the next, one step across. */
        private boolean steps(int dx, int dy, int dz, int nx, int ny, int nz)
        {
            if (!stands(nx, ny, nz))
                return false;
            if (ny == dy)
                return true;
            if (ny == dy - 1)
                return !solidAt(nx, dy + 1, nz);
            if (ny == dy + 1)
            {
                if (solidAt(dx, dy + 2, dz))
                    return false;
                int facing = stair[(dy * depth + nz) * width + nx];
                return facing == 1 && nz == dz + 1 || facing == 2 && nz == dz - 1;
            }
            return false;
        }

        /** Every place reachable from a start, or from which the start can be reached when walked backward. */
        boolean[] reach(int[] start, boolean backward)
        {
            var seen = new boolean[width * depth * height];
            var queue = new ArrayDeque<int[]>();
            int dx0 = start[0] - west;
            int dy0 = start[1] - low;
            int dz0 = start[2] - south;
            seen[(dy0 * depth + dz0) * width + dx0] = true;
            queue.add(new int[] { dx0, dy0, dz0 });
            while (!queue.isEmpty())
            {
                var at = queue.poll();
                for (var move : MOVES)
                {
                    int nx = at[0] + move[0];
                    int nz = at[2] + move[1];
                    for (int ny = at[1] - 1; ny <= at[1] + 1; ny++)
                    {
                        if (ny < 1 || ny >= height - 2 || nx < 0 || nx >= width || nz < 0 || nz >= depth)
                            continue;
                        int index = (ny * depth + nz) * width + nx;
                        if (seen[index])
                            continue;
                        boolean can = backward ? stands(at[0], at[1], at[2]) && steps(nx, ny, nz, at[0], at[1], at[2])
                                               : steps(at[0], at[1], at[2], nx, ny, nz);
                        if (can && stands(nx, ny, nz))
                        {
                            seen[index] = true;
                            queue.add(new int[] { nx, ny, nz });
                        }
                    }
                }
            }
            return seen;
        }
    }
}
