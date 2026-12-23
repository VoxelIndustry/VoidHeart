package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresTombsTest
{
    private static final long[]  SEEDS    = { 1, 42, 1234567, -987654321L };
    private static final int     HEADROOM = 3;
    private static final int[][] SIDES    = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    /** How far out of its box a tomb's air may be followed before it counts as open to the land. */
    private static final int     LEAK     = 2;

    @Test
    void everyDominionCutsThreeToFiveTombsOnBothSidesOfTheWay()
    {
        forEachDominion((seed, plan, dominion, tombs) ->
        {
            assertThat(tombs.tombs()).as("seed %d dominion %d", seed, dominion).hasSizeBetween(ShoresTombs.LEAST, ShoresTombs.MOST);
            int axis = plan.citadelX(dominion);
            assertThat(tombs.tombs()).as("seed %d dominion %d west of the way", seed, dominion).anyMatch(tomb -> tomb.x() < axis);
            assertThat(tombs.tombs()).as("seed %d dominion %d east of the way", seed, dominion).anyMatch(tomb -> tomb.x() > axis);
            assertThat(tombs.tombs()).as("seed %d dominion %d from the crown", seed, dominion)
                    .anyMatch(tomb -> tomb.approach() == ShoresTomb.Approach.CROWN);
            for (var tomb : tombs.tombs())
                assertThat(tomb.chambers()).hasSizeBetween(1, 3);
        });
    }

    @Test
    void tombsKeepClearOfTheWayTheBordersAndEachOther()
    {
        forEachDominion((seed, plan, dominion, tombs) ->
        {
            int west = VoidShores.dominionWest(dominion);
            for (var tomb : tombs.tombs())
            {
                assertThat(tomb.x()).isBetween(west + ShoresTombs.EDGE_CLEAR, west + VoidShores.DOMINION_WIDTH - ShoresTombs.EDGE_CLEAR);
                assertThat(Math.abs(tomb.x() - plan.citadelX(dominion))).isGreaterThanOrEqualTo(ShoresTombs.AXIS_CLEAR);
                for (var other : tombs.tombs())
                {
                    if (other != tomb)
                        assertThat(Math.abs(other.x() - tomb.x())).isGreaterThanOrEqualTo(ShoresTombs.GAP);
                }
            }
        });
    }

    @Test
    void nothingElseBuildsOverATomb()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            for (var structure : plan.structures(dominion))
            {
                if (structure == plan.tombs(dominion))
                    continue;
                for (int z = tomb.bounds()[2] - 4; z <= -(tomb.front() - ShoresTomb.LEDGE); z++)
                {
                    for (int x = tomb.x() - ShoresTomb.U_HALF; x <= tomb.x() + ShoresTomb.U_HALF; x++)
                        assertThat(structure.builtSpan(x, z)).as("seed %d: %s over the tomb at %d %d", seed, structure.getClass().getSimpleName(), x, z).isNull();
                }
                for (var tread : tomb.treads())
                {
                    for (int u = tread.u0(); u <= tread.u1(); u++)
                        assertThat(structure.builtSpan(tomb.x() + u, -tread.inland())).as("seed %d: %s over a tread", seed, structure.getClass().getSimpleName()).isNull();
                }
            }
        });
    }

    @Test
    void itsStairClimbsToTheDoorAndComesBackDown()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            var end = tomb.stairEnd();
            int[] start = { tomb.x() + (end.u0() + end.u1()) / 2, end.y() + 1, -end.inland() };
            int[] door = tomb.door();
            assertThat(walk(plan, tomb, start)).as("seed %d dominion %d: up the %s stair of the tomb at %d", seed, dominion, tomb.approach(), tomb.x())
                    .contains(key(door[0], door[1], door[2]));
            assertThat(walk(plan, tomb, door)).as("seed %d dominion %d: back down from the tomb at %d", seed, dominion, tomb.x())
                    .contains(key(start[0], start[1], start[2]));
        });
    }

    @Test
    void everySarcophagusIsWalkedToFromTheDoor()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            var reached = walk(plan, tomb, tomb.door());
            for (var chamber : tomb.chambers())
            {
                boolean beside = false;
                int[] foot = chamber.foot();
                for (int[] side : SIDES)
                    beside |= reached.contains(key(foot[0] + side[0], foot[1], foot[2] + side[1]));
                assertThat(beside).as("seed %d dominion %d: the %s sarcophagus of the tomb at %d", seed, dominion, chamber.slot(), tomb.x()).isTrue();
                assertThat(tomb.at(foot[0], foot[1], foot[2])).isEqualTo(ShoresBuild.SARCOPHAGUS);
                assertThat(tomb.at(chamber.head()[0], chamber.head()[1], chamber.head()[2])).isEqualTo(ShoresBuild.SARCOPHAGUS);
                assertThat(tomb.chamberOf(foot[0], foot[1], foot[2])).isSameAs(chamber);
            }
        });
    }

    @Test
    void alliciumHangsFromTheCeilingOfOneChamber()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            var bundles = tomb.allicium();
            assertThat(bundles).as("seed %d dominion %d: the tomb at %d", seed, dominion, tomb.x()).hasSizeBetween(2, 4);
            assertThat(tomb.chambers()).filteredOn(chamber -> bundles.stream().allMatch(bundle -> chamber.holds(bundle.x(), bundle.y(), bundle.z())))
                    .hasSize(1);
            for (var bundle : bundles)
            {
                assertThat(built(plan, bundle.x(), bundle.y(), bundle.z())).isEqualTo(ShoresBuild.ALLICIUM);
                assertThat(solid(plan, bundle.x(), bundle.y() + 1, bundle.z())).as("hung from stone").isTrue();
                for (int down = 1; down <= 2; down++)
                    assertThat(solid(plan, bundle.x(), bundle.y() - down, bundle.z())).as("air under it").isFalse();
            }
        });
    }

    @Test
    void itsStairsKeepTheAirOverThem()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            var treads = tomb.treads();
            for (int index = 0; index < treads.size(); index++)
            {
                var tread = treads.get(index);
                if (tread.landing())
                    continue;
                // A foot stair's top tread is its first, by the ledge; a crown stair's its last, by the landing
                boolean top = tomb.approach() == ShoresTomb.Approach.FOOT ? index == 0 : index == treads.size() - 2;
                for (int u = tread.u0(); u <= tread.u1(); u++)
                {
                    for (int up = 1; up <= (top ? HEADROOM - 1 : HEADROOM); up++)
                        assertThat(solid(plan, tomb.x() + u, tread.y() + up, -tread.inland()))
                                .as("seed %d: over the tread at %d %d %d", seed, tomb.x() + u, tread.y(), -tread.inland()).isFalse();
                }
            }
        });
    }

    @Test
    void itsRoomsAreShutButForTheDoor()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            int[] box = tomb.bounds();
            int[] door = tomb.door();
            var seen = new HashSet<Long>();
            var queue = new ArrayDeque<int[]>();
            int[] inside = { door[0], door[1], door[2] - ShoresTomb.LEDGE };
            queue.add(inside);
            seen.add(key(inside[0], inside[1], inside[2]));
            int[][] around = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
            while (!queue.isEmpty())
            {
                int[] at = queue.poll();
                for (int[] step : around)
                {
                    int x = at[0] + step[0], y = at[1] + step[1], z = at[2] + step[2];
                    // Out through the door onto the ledge is the way out; out through the front anywhere else is a leak, followed on
                    int u = at[0] - door[0], h = at[1] - door[1];
                    if (z > -tomb.front() && Math.abs(u) <= 1 && h >= 0 && h <= ShoresTomb.DOOR_SPRING - Math.abs(u))
                        continue;
                    if (solid(plan, x, y, z) || !seen.add(key(x, y, z)))
                        continue;
                    assertThat(x >= box[0] - LEAK && x <= box[3] + LEAK && y >= box[1] - LEAK && y <= box[4] + LEAK && z >= box[2] - LEAK)
                            .as("seed %d dominion %d: the tomb at %d is open at %d %d %d", seed, dominion, tomb.x(), x, y, z).isTrue();
                    queue.add(new int[] { x, y, z });
                }
            }
        });
    }

    @Test
    void theThroneCannotSeeTheLedge()
    {
        forEachTomb((seed, plan, dominion, tomb) ->
        {
            if (plan.pilgrim(dominion) == ShoresPilgrim.SEALED)
                return;
            int[] eye = plan.citadel(dominion).eye();
            int[] door = tomb.door();
            double tx = door[0] + 0.5, ty = door[1] + 1.6, tz = door[2] + 0.5;
            double dx = tx - (eye[0] + 0.5), dy = ty - (eye[1] + 0.5), dz = tz - (eye[2] + 0.5);
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            boolean hidden = false;
            for (double along = 2; along < length - 2 && !hidden; along += 0.5)
            {
                double share = along / length;
                int x = (int) Math.floor(eye[0] + 0.5 + dx * share);
                int y = (int) Math.floor(eye[1] + 0.5 + dy * share);
                int z = (int) Math.floor(eye[2] + 0.5 + dz * share);
                // The land hides it, not the spire's own walls round the eye
                hidden = plan.citadel(dominion).builtSpan(x, z) == null && solid(plan, x, y, z);
            }
            assertThat(hidden).as("seed %d dominion %d: the throne sees the tomb at %d", seed, dominion, tomb.x()).isTrue();
        });
    }

    @Test
    void tombsAreCutTheSameEveryTime()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            ShoresPlan.clear();
            var again = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var one = plan.tombs(dominion).tombs();
                var other = again.tombs(dominion).tombs();
                assertThat(other).hasSameSizeAs(one);
                for (int index = 0; index < one.size(); index++)
                {
                    assertThat(other.get(index).x()).isEqualTo(one.get(index).x());
                    assertThat(other.get(index).feet()).isEqualTo(one.get(index).feet());
                    assertThat(other.get(index).treads()).isEqualTo(one.get(index).treads());
                    assertThat(other.get(index).chambers().size()).isEqualTo(one.get(index).chambers().size());
                }
            }
        }
    }

    /** Every place feet can stand round the tomb walking from a place, stepping up only onto stairs, or dropping a block. */
    private static Set<Long> walk(ShoresPlan plan, ShoresTomb tomb, int[] from)
    {
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        seen.add(key(from[0], from[1], from[2]));
        queue.add(from);
        while (!queue.isEmpty())
        {
            int[] at = queue.poll();
            for (int[] side : SIDES)
            {
                int nx = at[0] + side[0];
                int nz = at[2] + side[1];
                if (!tomb.covers(nx, nz))
                    continue;
                for (int to : new int[] { at[1], at[1] + 1, at[1] - 1 })
                {
                    if (!stands(plan, nx, to, nz))
                        continue;
                    boolean up = to > at[1];
                    if (up && (built(plan, nx, to - 1, nz) != ShoresBuild.STAIR || solid(plan, at[0], at[1] + 2, at[2])))
                        continue;
                    if (seen.add(key(nx, to, nz)))
                        queue.add(new int[] { nx, to, nz });
                    break;
                }
            }
        }
        return seen;
    }

    private static boolean stands(ShoresPlan plan, int x, int y, int z)
    {
        return solid(plan, x, y - 1, z) && !solid(plan, x, y, z) && !solid(plan, x, y + 1, z);
    }

    /** What the coast's structures put at a block, the last of them over the others as the chunk writer lays them. */
    private static ShoresBuild built(ShoresPlan plan, int x, int y, int z)
    {
        var structures = plan.structures(ShoresTerrain.dominionNear(x));
        int land = ShoresTerrain.top(plan, x, z);
        for (int index = structures.size() - 1; index >= 0; index--)
        {
            var structure = structures.get(index);
            var span = structure.builtSpan(x, z);
            if (span == null || y < span[0] || y > span[1])
                continue;
            var build = structure.at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build;
        }
        return ShoresBuild.EMPTY;
    }

    private static boolean solid(ShoresPlan plan, int x, int y, int z)
    {
        var build = built(plan, x, y, z);
        if (build != ShoresBuild.EMPTY)
            return build.solid();
        int ground = ShoresTerrain.surface(plan, x, z);
        return ground != NONE && y <= ground;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    private interface DominionCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresTombs tombs);
    }

    private interface TombCheck
    {
        void check(long seed, ShoresPlan plan, int dominion, ShoresTomb tomb);
    }

    private static void forEachDominion(DominionCheck check)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
                check.check(seed, plan, dominion, plan.tombs(dominion));
        }
    }

    private static void forEachTomb(TombCheck check)
    {
        forEachDominion((seed, plan, dominion, tombs) -> tombs.tombs().forEach(tomb -> check.check(seed, plan, dominion, tomb)));
    }
}
