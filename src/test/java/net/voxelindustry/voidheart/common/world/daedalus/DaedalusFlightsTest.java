package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusFlightsTest
{
    private static final long[] SEEDS = { 1234L, -987654321L };
    private static final int PER_THEME = 8;
    private static final int SEARCH_RADIUS = 30;

    private static List<DistrictPos> stairwells()
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < PER_THEME; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < PER_THEME; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == DaedalusTheme.STAIRWELL)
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

    /** A painted district with this flight swung onto the given way, as the turntable would leave it. */
    private static DaedalusCanvas swungTo(DistrictPlan plan, DaedalusFlights.Flight flight, int way)
    {
        var canvas = painted(plan);
        if (way != flight.initial())
        {
            DaedalusFlights.unpaint(canvas, flight, flight.initial());
            DaedalusFlights.paint(canvas, flight, way);
        }
        return canvas;
    }

    private static Room roomOf(DistrictPlan plan, DaedalusFlights.Flight flight)
    {
        for (var room : plan.rooms())
        {
            if (DaedalusFlights.inRoom(plan, room) == flight)
                return room;
        }
        throw new AssertionError("No room holds " + flight);
    }

    private interface FlightCheck
    {
        void check(DistrictPlan plan, DaedalusFlights.Flight flight);
    }

    private static int eachFlight(FlightCheck check)
    {
        int flights = 0;
        for (long seed : SEEDS)
        {
            for (var pos : stairwells())
            {
                var plan = DistrictPlans.get(seed, pos);
                assertThat(DaedalusFlights.of(plan)).isEqualTo(plan.flights());
                for (var flight : plan.flights())
                {
                    flights++;
                    check.check(plan, flight);
                }
            }
        }
        return flights;
    }

    // ---------------------------------------------------------------------------------------------
    // Where the flights are
    // ---------------------------------------------------------------------------------------------

    @Test
    void flightsSwingOnlyInSquareStairwellAtriums_aFewToADistrict()
    {
        int flights = eachFlight((plan, flight) ->
        {
            var room = roomOf(plan, flight);
            assertThat(room.shape()).isEqualTo(RoomShape.ATRIUM);
            assertThat(room.cellsWide()).isEqualTo(room.cellsDeep()).isGreaterThanOrEqualTo(DaedalusFlights.MIN_CELLS);
            assertThat(flight.size() % 2).as("an even well, so a quarter turn keeps to whole blocks").isZero();
            assertThat(flight.deck()).isPositive();
            int k = DaedalusFlights.tier(flight);
            assertThat(k - room.minK()).isBetween(DaedalusFlights.LOWEST, DaedalusFlights.HIGHEST);
            assertThat(k).isLessThan(room.maxK());
            assertThat(flight.isWay(flight.initial())).isTrue();
        });
        assertThat(flights).as("swinging flights among %d stairwells", SEEDS.length * PER_THEME).isGreaterThanOrEqualTo(SEEDS.length * PER_THEME / 2);

        int others = 0;
        for (int x = -4; x <= 4; x++)
        {
            var pos = new DistrictPos(x, 3);
            if (DaedalusTheme.at(pos) == DaedalusTheme.STAIRWELL)
                continue;
            others++;
            assertThat(DaedalusFlights.of(DistrictPlans.get(SEEDS[0], pos))).as("flights in the %s at %s", DaedalusTheme.at(pos), pos).isEmpty();
        }
        assertThat(others).isPositive();
    }

    @Test
    void aFlightIsLaid_deckStairsDeck_onItsColumn_inAWellKeptClear()
    {
        eachFlight((plan, flight) ->
        {
            var canvas = painted(plan);
            int way = flight.initial();
            var climb = DaedalusMaterial.stairs(Compass.opposite(way));
            int lastStair = flight.deck() + DaedalusFlights.RISE - 1;
            for (int along = 0; along < flight.size(); along++)
            {
                for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                {
                    int x = flight.x(way, along, across);
                    int z = flight.z(way, along, across);
                    int y = flight.heightAt(along);
                    assertThat(canvas.get(x, y, z)).as("%s at %d along %d across", flight, along, across)
                                                   .isEqualTo(flight.isStair(along) ? climb : DaedalusMaterial.FLOOR);
                    int headroom = along == lastStair || !flight.isStair(along) ? 2 : DaedalusFlights.HEADROOM;
                    for (int up = 1; up <= headroom; up++)
                        assertThat(canvas.get(x, y + up, z).isPassable()).as("headroom %d over %s at %d along", up, flight, along).isTrue();
                }
            }
            // A stair for every block of rise, the last level with the high deck
            assertThat(flight.heightAt(flight.deck() - 1)).isEqualTo(flight.floorY());
            for (int along = flight.deck(); along <= lastStair; along++)
                assertThat(flight.heightAt(along) - flight.heightAt(along - 1)).isEqualTo(1);
            assertThat(flight.heightAt(lastStair)).isEqualTo(flight.highY()).isEqualTo(flight.heightAt(flight.size() - 1));

            int resting = 0;
            for (int x = flight.leadX(); x <= flight.leadX() + 1; x++)
            {
                for (int z = flight.leadZ(); z <= flight.leadZ() + 1; z++)
                {
                    assertThat(canvas.get(x, flight.groundY(), z).isPassable()).isFalse();
                    for (int y = flight.groundY() + 1; y <= flight.turntableY(); y++)
                        assertThat(canvas.get(x, y, z)).as("the column of %s at %d", flight, y).isEqualTo(DaedalusMaterial.COLUMN);
                    if (canvas.get(x, flight.turntableY() + 1, z).isStep())
                        resting++;
                }
            }
            assertThat(resting).as("middle stairs resting right on the turntable of %s", flight).isEqualTo(DaedalusFlights.WIDTH);

            // Nothing else stands in the well where it swings: no chandelier, no mob
            for (int z = flight.wellZ(); z < flight.wellZ() + flight.size(); z++)
            {
                for (int x = flight.wellX(); x < flight.wellX() + flight.size(); x++)
                {
                    for (int y = flight.floorY(); y <= flight.highY() + DaedalusFlights.HEADROOM; y++)
                    {
                        assertThat(canvas.isKeptClear(x, y, z)).isTrue();
                        if (!flight.isPivot(x, y, z) && !isOnFlight(flight, way, x, y, z))
                            assertThat(canvas.get(x, y, z)).as("the well of %s at %d %d %d", flight, x, y, z).isEqualTo(DaedalusMaterial.AIR);
                    }
                }
            }
        });
    }

    private static boolean isOnFlight(DaedalusFlights.Flight flight, int way, int x, int y, int z)
    {
        for (int along = 0; along < flight.size(); along++)
        {
            for (int across = 0; across < DaedalusFlights.WIDTH; across++)
            {
                if (flight.x(way, along, across) == x && flight.z(way, along, across) == z && flight.heightAt(along) == y)
                    return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------------------------------------
    // Its two ways
    // ---------------------------------------------------------------------------------------------

    @Test
    void aQuarterTurnAboutTheWellsMiddle_carriesItsFirstWayOntoItsSecond()
    {
        eachFlight((plan, flight) ->
        {
            assertThat(flight.other(flight.first())).isEqualTo(flight.second());
            assertThat(flight.other(flight.second())).isEqualTo(flight.first());
            assertThat(flight.turnsClockwise(flight.first())).isTrue();
            for (int along = -1; along <= flight.size(); along++)
            {
                for (int across = -1; across <= DaedalusFlights.WIDTH; across++)
                {
                    double dx = flight.x(flight.first(), along, across) + 0.5 - flight.centreX();
                    double dz = flight.z(flight.first(), along, across) + 0.5 - flight.centreZ();
                    // Clockwise seen from above: north turns east
                    assertThat(flight.x(flight.second(), along, across) + 0.5 - flight.centreX()).isEqualTo(-dz);
                    assertThat(flight.z(flight.second(), along, across) + 0.5 - flight.centreZ()).isEqualTo(dx);
                }
            }
            // Its low end lands on the side its way names, inside the walkway's rail
            for (int way : new int[] { flight.first(), flight.second() })
            {
                int lowX = flight.x(way, -1, 0), lowZ = flight.z(way, -1, 0);
                int highX = flight.x(way, flight.size(), 0), highZ = flight.z(way, flight.size(), 0);
                double lowOut = (lowX + 0.5 - flight.centreX()) * Compass.dx(way) + (lowZ + 0.5 - flight.centreZ()) * Compass.dz(way);
                double highOut = (highX + 0.5 - flight.centreX()) * Compass.dx(way) + (highZ + 0.5 - flight.centreZ()) * Compass.dz(way);
                assertThat(lowOut).isEqualTo(flight.size() / 2.0 + 0.5);
                assertThat(highOut).isEqualTo(-(flight.size() / 2.0 + 0.5));
            }
        });
    }

    @Test
    void neitherWayLands_whereAWallFlightReachesOrLeavesItsWalkways()
    {
        eachFlight((plan, flight) ->
        {
            var room = roomOf(plan, flight);
            int k = DaedalusFlights.tier(flight);
            int below = DaedalusFlights.wallFlightSide(room, k - 1);
            int above = DaedalusFlights.wallFlightSide(room, k + 1);
            for (int way : new int[] { flight.first(), flight.second() })
            {
                assertThat(way).as("the low landing of %s", flight).isNotEqualTo(below);
                assertThat(Compass.opposite(way)).as("the high landing of %s", flight).isNotEqualTo(above);
            }
        });
    }

    @Test
    void bothWaysClimb_fromTheLowWalkwayToTheHighOne_withoutJumping_andOpenOnlyTheirOwnRails()
    {
        eachFlight((plan, flight) ->
        {
            for (int way : new int[] { flight.first(), flight.second() })
            {
                var canvas = swungTo(plan, flight, way);
                int other = flight.other(way);
                for (int end = 0; end < 2; end++)
                {
                    boolean high = end == 1;
                    int y = flight.landingY(high) + 1;
                    for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                    {
                        int gap = high ? flight.size() : -1;
                        assertThat(canvas.get(flight.x(way, gap, across), y, flight.z(way, gap, across))).isEqualTo(DaedalusMaterial.AIR);
                        assertThat(DaedalusPalette.isRail(canvas.raw(flight.x(other, gap, across), y, flight.z(other, gap, across))))
                                .as("the rail where %s's other way lands", flight).isTrue();
                        // The walkway inside the rail is there to step onto
                        for (int inward = 2; inward <= DistrictPainter.RING_WIDTH; inward++)
                        {
                            int along = high ? flight.size() - 1 + inward : -inward;
                            int x = flight.x(way, along, across), z = flight.z(way, along, across);
                            assertThat(canvas.get(x, y - 1, z).isPassable()).as("the walkway beside %s at %d %d", flight, x, z).isFalse();
                            assertThat(canvas.get(x, y, z).isPassable() && canvas.get(x, y + 1, z).isPassable()).as("room on the walkway beside %s", flight).isTrue();
                        }
                    }
                }

                var walker = new DaedalusWalker(canvas, false);
                int startX = flight.x(way, -2, 0), startZ = flight.z(way, -2, 0);
                walker.walkFrom(startX, flight.floorY() + 1, startZ);
                for (int along = 0; along < flight.size(); along++)
                {
                    for (int across = 0; across < DaedalusFlights.WIDTH; across++)
                        assertThat(walker.hasReached(flight.x(way, along, across), flight.heightAt(along) + 1, flight.z(way, along, across)))
                                .as("%s laid %d, %d along", flight, way, along).isTrue();
                }
                assertThat(walker.hasReached(flight.x(way, flight.size() + 1, 0), flight.highY() + 1, flight.z(way, flight.size() + 1, 0))).isTrue();
            }
        });
    }
}
