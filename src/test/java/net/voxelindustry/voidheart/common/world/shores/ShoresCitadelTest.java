package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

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
     * Someone digging through everything that gives, the land, the way and the rock under the floor, gets into no hall: only its way in
     * leads there.
     */
    @Test
    void noHallCanBeDugInto()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                int wide = 2 * ShoresCitadel.HALF + 3, deep = ShoresCitadel.LENGTH + 2, high = ShoresCitadel.BELOW + ShoresCitadel.ABOVE + 2;
                var reached = new boolean[wide * deep * high];
                var next = new java.util.ArrayDeque<Integer>();
                next.add(0);
                reached[0] = true;
                int count = 0;
                while (!next.isEmpty())
                {
                    int cell = next.poll();
                    count++;
                    int i = cell % wide, j = cell / wide % deep, k = cell / wide / deep;
                    int u = i - ShoresCitadel.HALF - 1, v = j - 1, h = k - ShoresCitadel.BELOW - 1;
                    assertThat(citadel.inHall(citadel.axis() + u + 0.5, citadel.level() + h + 0.5, -(citadel.forecourt() + v) + 0.5))
                            .as("seed %d dominion %d dug into its hall at %d,%d,%d", seed, dominion, u, v, h).isFalse();
                    for (int[] step : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } })
                    {
                        int ni = i + step[0], nj = j + step[1], nk = k + step[2];
                        if (ni < 0 || ni >= wide || nj < 0 || nj >= deep || nk < 0 || nk >= high)
                            continue;
                        int to = ni + wide * (nj + deep * nk);
                        if (reached[to] || !digs(citadel, ni - ShoresCitadel.HALF - 1, nj - 1, nk - ShoresCitadel.BELOW - 1))
                            continue;
                        reached[to] = true;
                        next.add(to);
                    }
                }
                assertThat(count).as("the dig went round the citadel").isGreaterThan(wide * deep * high / 3);
            }
        }
    }

    /** Whether a digger gets through a block of the citadel, its way in taken as shut. */
    private static boolean digs(ShoresCitadel citadel, int u, int v, int h)
    {
        boolean wayIn = v == ShoresCitadel.GRILLE_V && Math.abs(u) <= ShoresCitadel.PAVED_HALF && h >= 0 && h <= ShoresCitadel.GATE_TOP;
        int x = citadel.axis() + u, z = -(citadel.forecourt() + v);
        return switch (citadel.at(x, citadel.level() + h, z, 0))
        {
            case EMPTY, AIR -> !wayIn;
            case FILL -> true;
            // Beside the forecourt the way's own stone, which is quarried
            default -> !citadel.sealed(x, z);
        };
    }

    /**
     * Only the Precentor's gatehouse and the sealed throne's are barred by a grille, which fills the passage from wall to wall and floor to arch, so nothing
     * slips past it, and is listed bottom course first.
     */
    @Test
    void onlyThePrecentorsAndTheSealedGatehousesAreBarred()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var where = "seed " + seed + " dominion " + dominion;
                if (!citadel.grand() && !citadel.bound())
                {
                    assertThat(citadel.grille()).as(where).isEmpty();
                    continue;
                }
                var grille = citadel.grille();
                assertThat(grille).as(where).isNotEmpty();
                for (int i = 1; i < grille.size(); i++)
                    assertThat(grille.get(i)[1]).as(where + " bottom course first").isGreaterThanOrEqualTo(grille.get(i - 1)[1]);
                int z = grille.getFirst()[2];
                for (int[] cell : grille)
                {
                    assertThat(cell[2]).as(where).isEqualTo(z);
                    assertThat(citadel.at(cell[0], cell[1], cell[2], 0)).as(where + " grille at " + cell[0] + " " + cell[1]).isEqualTo(ShoresBuild.GRILLE);
                }
                // Round it, the gatehouse's stone, the floor under it and nothing open
                for (int x = citadel.axis() - ShoresCitadel.PAVED_HALF - 1; x <= citadel.axis() + ShoresCitadel.PAVED_HALF + 1; x++)
                {
                    for (int y = citadel.level() - 1; y <= citadel.level() + ShoresCitadel.GATE_TOP + 1; y++)
                    {
                        var build = citadel.at(x, y, z, 0);
                        assertThat(build.solid()).as(where + " closed at " + x + " " + y).isTrue();
                    }
                }
            }
        }
    }

    @Test
    void theSealedPilgrimsApparatusStandsOnItsThronesSeat()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var where = "seed " + seed + " dominion " + dominion;
                assertThat(citadel.bound()).as(where).isEqualTo(dominion == ShoresLanding.SEALED);
                if (!citadel.bound())
                {
                    assertThat(citadel.apparatus()).as(where).isNull();
                    continue;
                }
                int[] foot = citadel.apparatus();
                assertThat(citadel.at(foot[0], foot[1], foot[2], 0)).as(where).isEqualTo(ShoresBuild.APPARATUS);
                assertThat(citadel.at(foot[0], foot[1] - 1, foot[2], 0)).as(where + " on the seat").isEqualTo(ShoresBuild.ASHLAR);
                assertThat(foot[0]).as(where).isEqualTo(citadel.axis());
                assertThat(foot[2]).as(where + " behind where a player stands before the throne").isLessThan(citadel.beforeThrone()[2]);
            }
        }
    }

    /**
     * Walks every paved lane from the way's start, over the forecourt and through the gate, up the hall and the dais to stand before the throne: a block
     * up only by a stair, never a drop, never a wall, and always room overhead. The Precentor's grille lifts for whoever may pass, so it walks through it.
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

    /**
     * Only the sealed throne's citadel holds felled automatons, in its hall, before it and along its way, every one of their blocks where the citadel says and
     * none standing in another. The walk to the throne above goes past them all.
     */
    @Test
    void automatonsLieFelledAboutTheSealedThroneAlone()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var where = "seed " + seed + " dominion " + dominion;
                if (!citadel.bound())
                {
                    assertThat(citadel.felled()).as(where).isEmpty();
                    continue;
                }
                int onWay = 0;
                int inHall = 0;
                var taken = new HashSet<List<Integer>>();
                for (var mess : citadel.felled())
                {
                    if (-mess.z() < citadel.forecourt())
                        onWay++;
                    else if (citadel.inHall(mess.x() + 0.5, mess.y(), mess.z() + 0.5))
                        inHall++;
                    for (var cell : mess.cells())
                    {
                        var at = where + " " + mess + " " + cell.part() + " at " + cell.x() + " " + cell.y() + " " + cell.z();
                        assertThat(taken.add(List.of(cell.x(), cell.y(), cell.z()))).as(at + " in no other").isTrue();
                        assertThat(citadel.at(cell.x(), cell.y(), cell.z(), land(plan, cell.x(), -cell.z()))).as(at).isEqualTo(ShoresBuild.FELLED);
                        assertThat(citadel.felledAt(cell.x(), cell.y(), cell.z())).as(at).isEqualTo(cell);
                        if (!mess.pose().hulk() && cell.y() == mess.y())
                            assertThat(solid(plan, citadel, cell.x(), cell.y() - 1, -cell.z())).as(at + " on the ground").isTrue();
                    }
                }
                assertThat(onWay).as(where + " along the way").isBetween(1, ShoresCitadel.FELLED_ON_WAY);
                assertThat(inHall).as(where + " on the hall's floor").isGreaterThanOrEqualTo(7);
            }
        }
    }

    /** Each hulk is sunk in a hollow of its wall, which stays shut behind it, with cracked stone all round it and every crack where the citadel says. */
    @Test
    void hulksAreDrivenIntoWallsCrackedAllRoundThem()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            var citadel = plan.citadel(ShoresLanding.SEALED);
            var hulks = citadel.felled().stream().filter(mess -> mess.pose().hulk()).toList();
            assertThat(hulks).as("seed %d", seed).hasSize(3);
            for (var hulk : hulks)
            {
                var where = "seed " + seed + " " + hulk;
                int right = Compass.opposite(hulk.facing()) + 1 & 3;
                int left = 0, rightward = 0, over = 0, under = 0;
                for (int across = -MessImpact.MIDDLE; across <= MessImpact.MIDDLE; across++)
                {
                    int x = hulk.x() + across * Compass.dx(right);
                    int z = hulk.z() + across * Compass.dz(right);
                    for (int up = -MessImpact.FOOT_ROW; up < MessImpact.ROWS - MessImpact.FOOT_ROW; up++)
                    {
                        int y = hulk.y() + up;
                        if (up >= 0 && MessImpact.reach(across, up) < 1)
                            assertThat(citadel.at(x - Compass.dx(hulk.facing()), y, z - Compass.dz(hulk.facing()), 0).solid())
                                    .as(where + " wall behind at " + across + " " + up).isTrue();
                        if (citadel.at(x, y, z, 0) != ShoresBuild.CRACKED)
                            continue;
                        var crack = citadel.crackAt(x, y, z);
                        assertThat(crack).as(where).isEqualTo(MessImpact.crack(across, up, hulk.facing()));
                        assertThat(crack.row() + 1 & 1).as(where + " its courses in line with the wall's").isEqualTo(y & 1);
                        if (across < -1)
                            left++;
                        if (across > 1)
                            rightward++;
                        if (up > 7)
                            over++;
                        if (up < 0)
                            under++;
                    }
                }
                assertThat(left).as(where + " cracked to its left").isGreaterThan(10);
                assertThat(rightward).as(where + " cracked to its right").isGreaterThan(10);
                assertThat(over).as(where + " cracked over it").isGreaterThan(5);
                if (hulk.y() > citadel.level() + MessImpact.FOOT_ROW)
                    assertThat(under).as(where + " cracked under it").isGreaterThan(3);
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
            return build.solid() && build != ShoresBuild.GRILLE;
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

    /** How much room a pilgrim takes about a station: half its width and its height, rounded out to blocks. */
    private static final double PILGRIM_HALF   = 0.6;
    private static final double PILGRIM_HEIGHT = 3.5;

    @Test
    void aPilgrimsStationsHangInTheOpenHall()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var stations = citadel.stations();
                assertThat(stations).hasSizeGreaterThan(2);
                for (var station : stations)
                {
                    assertThat(citadel.inHall(station[0], station[1], station[2])).as("seed %d dominion %d station in the hall", seed, dominion).isTrue();
                    for (int x = (int) Math.floor(station[0] - PILGRIM_HALF); x <= (int) Math.floor(station[0] + PILGRIM_HALF); x++)
                        for (int z = (int) Math.floor(station[2] - PILGRIM_HALF); z <= (int) Math.floor(station[2] + PILGRIM_HALF); z++)
                            for (int y = (int) Math.floor(station[1]); y <= (int) Math.floor(station[1] + PILGRIM_HEIGHT); y++)
                                assertThat(citadel.at(x, y, z, 0)).as("seed %d dominion %d station clear at %d %d %d", seed, dominion, x, y, z)
                                        .isEqualTo(ShoresBuild.AIR);
                    // It hangs over something, a little off it
                    int under = (int) Math.floor(station[1]) - 1;
                    assertThat(citadel.at((int) Math.floor(station[0]), under, (int) Math.floor(station[2]), 0)).isEqualTo(ShoresBuild.AIR);
                    assertThat(citadel.at((int) Math.floor(station[0]), under - 1, (int) Math.floor(station[2]), 0).solid()).isTrue();
                }
            }
        }
    }

    /** Each slab stands a block out of the floor, climbed from the floor by one stair at each end, with room over its stairs and top. */
    @Test
    void theHallsSlabsAreClimbedByAStairAtEachEnd()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                int floor = citadel.level();
                assertThat(citadel.slabs()).hasSizeGreaterThan(3);
                for (int[] slab : citadel.slabs())
                {
                    String where = "seed " + seed + " dominion " + dominion + " slab at " + slab[0] + " " + slab[1];
                    for (int x = slab[0]; x <= slab[2]; x++)
                    {
                        for (int z = slab[1]; z <= slab[3]; z++)
                        {
                            assertThat(citadel.at(x, floor, z, 0)).as(where).isEqualTo(ShoresBuild.FLAGSTONE);
                            // The Lamplighter's lamps stand on its slabs' middles, the rest of each top left to walk round them
                            if (lampOver(citadel, x, z))
                                continue;
                            for (int y = floor + 1; y <= floor + HEADROOM; y++)
                                assertThat(citadel.at(x, y, z, 0)).as(where + " room over its top").isEqualTo(ShoresBuild.AIR);
                        }
                        // Climbing north onto it from its south end, south onto it from its north end, each stair from the open floor
                        assertThat(citadel.at(x, floor, slab[3] + 1, 0)).as(where + " south stair").isEqualTo(ShoresBuild.STAIR);
                        assertThat(citadel.at(x, floor, slab[1] - 1, 0)).as(where + " north stair").isEqualTo(ShoresBuild.STAIR_SOUTH);
                        for (int z : new int[] { slab[3] + 1, slab[1] - 1 })
                            for (int y = floor + 1; y <= floor + HEADROOM; y++)
                                assertThat(citadel.at(x, y, z, 0)).as(where + " room over its stair").isEqualTo(ShoresBuild.AIR);
                        for (int z : new int[] { slab[3] + 2, slab[1] - 2 })
                        {
                            assertThat(citadel.at(x, floor, z, 0)).as(where + " open floor before its stair").isEqualTo(ShoresBuild.AIR);
                            assertThat(citadel.at(x, floor - 1, z, 0).solid()).as(where + " floor before its stair").isTrue();
                        }
                    }
                }
                // The open floor leaves the slabs and the dais out
                for (int[] cell : citadel.hallFloor())
                {
                    assertThat(citadel.at(cell[0], floor, cell[1], 0)).isEqualTo(ShoresBuild.AIR);
                    assertThat(citadel.inHall(cell[0] + 0.5, floor, cell[1] + 0.5)).isTrue();
                }
            }
        }
    }

    private static boolean lampOver(ShoresCitadel citadel, int x, int z)
    {
        for (var props : List.of(citadel.lamps(), citadel.tallies()))
            for (int[] prop : props)
                if (prop[0] == x && prop[2] == z)
                    return true;
        return false;
    }

    /**
     * Only the Lamplighter's hall has lamps, each on a stand of ashlar on a slab's middle or the open floor, every lamp a block out of the way of its
     * stations, the slabs' stairs and the dais's, and the floor round each stand open enough to kindle it from.
     */
    @Test
    void theLamplightersLampsStandOnSlabsAndTheOpenFloor()
    {
        standOnSlabsAndTheOpenFloor("lamp", ShoresCitadel::lamplit, ShoresCitadel::lamps, ShoresCitadel.LAMPS.length, ShoresCitadel.LAMP_STAND, ShoresBuild.LAMP);
    }

    /** Only the Tallyman's hall has tally stones, laid as the lamps are, and no place on its open floor lies too far from one to reach it in a count. */
    @Test
    void theTallymansStonesStandOnSlabsAndTheOpenFloorNearEverywhere()
    {
        standOnSlabsAndTheOpenFloor("tally stone", ShoresCitadel::tallied, ShoresCitadel::tallies, ShoresCitadel.TALLIES.length, ShoresCitadel.TALLY_STAND,
                ShoresBuild.TALLY);
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                if (!citadel.tallied())
                    continue;
                var stones = citadel.tallies();
                for (int[] cell : citadel.hallFloor())
                {
                    double nearest = Double.POSITIVE_INFINITY;
                    for (int[] stone : stones)
                        nearest = Math.min(nearest, Math.hypot(cell[0] - stone[0], cell[1] - stone[2]));
                    assertThat(nearest).as("seed %d floor at %d %d from its nearest stone", seed, cell[0], cell[1]).isLessThanOrEqualTo(TALLY_FARTHEST);
                }
            }
        }
    }

    /** How far from a tally stone any open floor cell of the Tallyman's hall may lie, as its count is timed for (TallymanPatternTest). */
    private static final double TALLY_FARTHEST = 16;

    private static void standOnSlabsAndTheOpenFloor(String name, java.util.function.Predicate<ShoresCitadel> has,
                                                    java.util.function.Function<ShoresCitadel, List<int[]>> props, int count, int stand, ShoresBuild build)
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            int holding = 0;
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                if (!has.test(citadel))
                {
                    assertThat(props.apply(citadel)).isEmpty();
                    continue;
                }
                holding++;
                int floor = citadel.level();
                var all = props.apply(citadel);
                assertThat(all).hasSize(count);
                for (int[] prop : all)
                {
                    String where = "seed " + seed + " " + name + " at " + prop[0] + " " + prop[2];
                    assertThat(citadel.inHall(prop[0] + 0.5, prop[1], prop[2] + 0.5)).as(where + " in the hall").isTrue();
                    assertThat(citadel.at(prop[0], prop[1], prop[2], 0)).as(where).isEqualTo(build);
                    for (int y = prop[1] - stand; y < prop[1]; y++)
                        assertThat(citadel.at(prop[0], y, prop[2], 0)).as(where + " stand").isEqualTo(ShoresBuild.ASHLAR);
                    int foot = prop[1] - stand;
                    boolean onSlab = foot == floor + 1;
                    assertThat(onSlab || foot == floor).as(where + " on a slab or the floor").isTrue();
                    if (onSlab)
                        assertThat(citadel.at(prop[0], foot - 1, prop[2], 0)).as(where + " stands on its slab").isEqualTo(ShoresBuild.FLAGSTONE);
                    else
                        assertThat(citadel.at(prop[0], foot - 1, prop[2], 0).solid()).as(where + " stands on the floor").isTrue();
                    for (var station : citadel.stations())
                        assertThat(Math.hypot(station[0] - prop[0] - 0.5, station[2] - prop[2] - 0.5)).as(where + " clear of a station").isGreaterThan(2);
                    // Some block beside its stand is clear to stand on and work it from
                    int open = 0;
                    for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                    {
                        var beside = citadel.at(prop[0] + side[0], foot, prop[2] + side[1], 0);
                        assertThat(beside).as(where + " beside its stand").isNotIn(ShoresBuild.STAIR, ShoresBuild.STAIR_SOUTH);
                        if (beside == ShoresBuild.AIR && citadel.at(prop[0] + side[0], foot + 1, prop[2] + side[1], 0) == ShoresBuild.AIR)
                            open++;
                    }
                    assertThat(open).as(where + " open sides").isGreaterThanOrEqualTo(2);
                    // Its keeper drifts straight from station to station, and never into a stand on the way
                    var stations = citadel.stations();
                    for (var from : stations)
                        for (var to : stations)
                            for (double t = 0; t <= 1; t += 0.02)
                            {
                                double x = from[0] + (to[0] - from[0]) * t, z = from[2] + (to[2] - from[2]) * t;
                                boolean clearX = x + PILGRIM_HALF <= prop[0] || x - PILGRIM_HALF >= prop[0] + 1;
                                boolean clearZ = z + PILGRIM_HALF <= prop[2] || z - PILGRIM_HALF >= prop[2] + 1;
                                assertThat(clearX || clearZ).as(where + " clear of the drift at %.1f %.1f", x, z).isTrue();
                            }
                }
            }
            assertThat(holding).as("seed %d holds one hall with %ss", seed, name).isEqualTo(1);
        }
    }

    @Test
    void theWayInsVeilClosesThePassageWhole()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                var cells = citadel.wayIn();
                assertThat(cells).isNotEmpty();
                int z = cells.getFirst()[2];
                var closed = new java.util.HashSet<Long>();
                for (int[] cell : cells)
                {
                    assertThat(cell[2]).isEqualTo(z);
                    assertThat(citadel.at(cell[0], cell[1], cell[2], 0)).as("seed %d dominion %d way in at %d %d", seed, dominion, cell[0], cell[1])
                            .isEqualTo(ShoresBuild.AIR);
                    assertThat(citadel.inHall(cell[0] + 0.5, cell[1], cell[2] + 0.5)).isFalse();
                    assertThat(citadel.inHall(cell[0] + 0.5, cell[1], cell[2] - 0.5)).isTrue();
                    closed.add((long) cell[0] << 32 | cell[1] & 0xFFFFFFFFL);
                }
                // Nothing of the passage at that face is left open
                int[] hall = citadel.hall();
                for (int x = hall[0]; x <= hall[3]; x++)
                    for (int y = hall[1]; y <= hall[4]; y++)
                        if (citadel.at(x, y, z, 0) == ShoresBuild.AIR)
                            assertThat(closed).as("seed %d dominion %d open at %d %d", seed, dominion, x, y).contains((long) x << 32 | y & 0xFFFFFFFFL);
            }
        }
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

    /** By every throne but the sealed one its pilgrim's window stands on either side, the hall before it and the wall's outer stone behind it. */
    @Test
    void thronesHaveTheirPilgrimsWindows()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
            {
                var citadel = plan.citadel(dominion);
                assertThat(citadel.windows()).as("seed %d dominion %d", seed, dominion).hasSize(citadel.bound() ? 0 : 2);
                for (var window : citadel.windows())
                {
                    assertThat(window.glass()).isEqualTo(StainedGlass.of(plan.pilgrim(dominion)));
                    window.forEach((x, y, z, tile) ->
                    {
                        assertThat(citadel.at(x, y, z, 0)).isEqualTo(ShoresBuild.WINDOW);
                        assertThat(citadel.at(x, y, z - 1, 0)).isEqualTo(ShoresBuild.ASHLAR);
                        assertThat(citadel.at(x, y, z + 1, 0)).isEqualTo(ShoresBuild.AIR);
                    });
                }
            }
        }
    }
}
