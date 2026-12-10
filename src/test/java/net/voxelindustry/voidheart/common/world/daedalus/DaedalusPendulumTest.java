package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.ALONG_X;
import static net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.ALONG_Z;
import static org.junit.jupiter.api.Assertions.*;

class DaedalusPendulumTest
{
    private static final long[] SEEDS = { 0L, 1234L, -987654321L, 7L, 42L };
    private static final int PER_SEED = 6;
    private static final int SEARCH_RADIUS = 30;
    private static final int SAMPLES = 24;

    private static List<DistrictPos> districtsOf(DaedalusTheme theme, int wanted)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < wanted; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < wanted; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == theme)
                    found.add(pos);
            }
        }
        return found;
    }

    private static DaedalusCanvas painted(DistrictPlan plan)
    {
        var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
        canvas.reset(plan.pos.originX(), plan.pos.originZ());
        DistrictPainter.paint(plan, canvas);
        return canvas;
    }

    @Test
    void everyStairwellHangsItsPendulumOverAnAtriumsWell_joiningNoGarrison()
    {
        int checked = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.STAIRWELL, PER_SEED))
            {
                var plan = DistrictPlanner.generate(seed, pos);
                String where = pos + " seed " + seed;
                var well = plan.pendulum();
                assertNotNull(well, "No atrium for a Pendulum in " + where);
                assertTrue(well.floors().size() >= DaedalusPendulum.MIN_FLOORS);
                var pendulums = plan.mobs().placements().stream().filter(placement -> placement.mob() == DaedalusMob.PENDULUM).toList();
                assertEquals(1, pendulums.size(), "Pendulums in " + where);
                var placement = pendulums.getFirst();
                assertEquals(DaedalusMobPlan.NO_GARRISON, placement.garrison());
                assertNull(placement.elite());

                var spot = DaedalusMobSpots.find(new DaedalusCanvas(16, 16), plan.pos, placement, new HashSet<>());
                assertNotNull(spot);
                assertTrue(spot.x() >= well.minX() && spot.x() <= well.maxX() && spot.z() >= well.minZ() && spot.z() <= well.maxZ(), "Not over the well: " + where);
                int start = DaedalusPendulum.startFloor(plan, well);
                assertTrue(start >= 0, "No walkway clear of the landings in " + where);
                assertEquals(well.floors().get(start) + 1, spot.y(), "Not at its middle walkway: " + where);
                checked++;
            }
        }
        assertEquals(SEEDS.length * PER_SEED, checked);
    }

    @Test
    void itsSwingAndChainOnlyEverPassThroughOpenAir_underItsWinch()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.STAIRWELL, 3))
            {
                var plan = DistrictPlanner.generate(seed, pos);
                var well = plan.pendulum();
                var canvas = painted(plan);
                String where = pos + " seed " + seed;
                int middleX = (int) Math.floor(well.centreX()), middleZ = (int) Math.floor(well.centreZ());
                assertNotEquals(DaedalusMaterial.AIR, canvas.get(middleX, well.topAir() + 1, middleZ), "No ceiling for its winch in " + where);
                for (int axis : new int[] { ALONG_X, ALONG_Z })
                {
                    for (int floor = 0; floor < well.floors().size(); floor++)
                    {
                        for (int sample = -SAMPLES; sample <= SAMPLES; sample++)
                        {
                            double[] at = PendulumSwing.at(well, axis, floor, sample / (double) SAMPLES);
                            double x = well.centreX() + (axis == ALONG_X ? at[0] : 0);
                            double z = well.centreZ() + (axis == ALONG_Z ? at[0] : 0);
                            String what = "swinging " + (axis == ALONG_X ? "along x" : "along z") + " over walkway " + floor + " at " + sample + " in " + where;
                            assertOpen(canvas, x, at[1], z, PendulumSwing.WIDTH / 2, PendulumSwing.HEIGHT, "Its body is in a block " + what);
                            // Its chain, from the top of its body to the winch
                            double top = at[1] + PendulumSwing.HEIGHT;
                            double anchor = PendulumSwing.anchorY(well);
                            for (int link = 0; link <= 32; link++)
                            {
                                double t = link / 32.0;
                                assertOpen(canvas, x + (well.centreX() - x) * t, top + (anchor - top) * t, z + (well.centreZ() - z) * t, 0, 0,
                                        "Its chain runs through a block " + what);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void eachEndOfItsSwingLashesAWalkwayBehindItsRail()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.STAIRWELL, 3))
            {
                var plan = DistrictPlanner.generate(seed, pos);
                var well = plan.pendulum();
                var canvas = painted(plan);
                for (int axis : new int[] { ALONG_X, ALONG_Z })
                {
                    for (int side : new int[] { -1, 1 })
                    {
                        for (int floor = 0; floor < well.floors().size(); floor++)
                        {
                            int y = well.floors().get(floor);
                            double edge = well.centre(axis) + side * well.half(axis);
                            int rail = (int) Math.floor(edge + (side > 0 ? 0.5 : -0.5));
                            int across = (int) Math.floor(well.centre(1 - axis));
                            String where = "walkway " + floor + " " + (axis == ALONG_X ? "x" : "z") + side + " in " + pos + " seed " + seed;
                            // A wall flight climbing through the walkway may leave a hole in it, but most of what the lash sweeps is floor
                            var zone = PendulumSwing.lashZone(well, axis, side, floor);
                            int floored = 0, columns = 0;
                            for (int bz = (int) Math.floor(zone[2]); bz < (int) Math.ceil(zone[5]); bz++)
                            {
                                for (int bx = (int) Math.floor(zone[0]); bx < (int) Math.ceil(zone[3]); bx++)
                                {
                                    boolean beyondWell = axis == ALONG_X ? bx < well.minX() || bx > well.maxX() : bz < well.minZ() || bz > well.maxZ();
                                    if (!beyondWell)
                                        continue;
                                    columns++;
                                    if (canvas.get(bx, y, bz) != DaedalusMaterial.AIR)
                                        floored++;
                                }
                            }
                            assertTrue(floored * 2 >= columns, "Only " + floored + " of " + columns + " floored on " + where);
                            var railBlock = axis == ALONG_X ? canvas.get(rail, y + 1, across) : canvas.get(across, y + 1, rail);
                            assertTrue(DaedalusPalette.isRail(railBlock.ordinal()) || railBlock == DaedalusMaterial.AIR, railBlock + " where a rail stands on " + where);
                        }
                    }
                }
            }
        }
    }

    @Test
    void anAtriumWithASwingingFlightOnlyGivesItTheWalkwaysAboveTheFlightsHeadroom()
    {
        int withFlight = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.STAIRWELL, PER_SEED))
            {
                var plan = DistrictPlanner.generate(seed, pos);
                for (var room : plan.rooms())
                {
                    var flight = DaedalusFlights.inRoom(plan, room);
                    if (room.shape() != RoomShape.ATRIUM || flight == null)
                        continue;
                    var well = DaedalusPendulum.wellOf(plan, room);
                    if (well == null)
                        continue;
                    withFlight++;
                    for (int floor = 0; floor < well.floors().size(); floor++)
                        assertTrue(PendulumSwing.lowestFeet(well, floor) > flight.highY() + DaedalusFlights.HEADROOM, "Its swing dips into the flight's headroom");
                }
                // An open, wide atrium is taken before one a flight crosses
                var chosen = plan.pendulumAtrium();
                boolean openWide = java.util.Arrays.stream(plan.rooms()).anyMatch(room -> room.shape() == RoomShape.ATRIUM && DaedalusFlights.inRoom(plan, room) == null
                                                                          && Math.min(room.cellsWide(), room.cellsDeep()) >= DaedalusPendulum.WIDE_CELLS
                                                                          && DaedalusPendulum.wellOf(plan, room) != null);
                if (openWide)
                    assertNull(DaedalusFlights.inRoom(plan, chosen), "A flight crosses its well in " + pos + " though an open one stands");
            }
        }
        assertTrue(withFlight > 0, "No atrium with a flight was tried");
    }

    @Test
    void onlyStairwellsHaveOne_theSameWhereverItIsAsked()
    {
        for (var theme : DaedalusTheme.values())
        {
            if (theme == DaedalusTheme.STAIRWELL)
                continue;
            for (var pos : districtsOf(theme, 2))
                assertNull(DistrictPlanner.generate(SEEDS[0], pos).pendulum(), "A Pendulum in a " + theme + " district at " + pos);
        }
        var pos = districtsOf(DaedalusTheme.STAIRWELL, 1).getFirst();
        assertEquals(DistrictPlanner.generate(SEEDS[1], pos).pendulum(), DistrictPlanner.generate(SEEDS[1], pos).pendulum());
    }

    private static void assertOpen(DaedalusCanvas canvas, double x, double y, double z, double halfWidth, double height, String message)
    {
        for (int by = (int) Math.floor(y); by <= (int) Math.floor(y + height); by++)
        {
            for (int bz = (int) Math.floor(z - halfWidth); bz <= (int) Math.floor(z + halfWidth); bz++)
            {
                for (int bx = (int) Math.floor(x - halfWidth); bx <= (int) Math.floor(x + halfWidth); bx++)
                {
                    var block = canvas.get(bx, by, bz);
                    assertEquals(DaedalusMaterial.AIR, block, message + ": " + block + " at " + bx + " " + by + " " + bz);
                }
            }
        }
    }
}
