package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusBulkheadsTest
{
    private static final long[] SEEDS = { 1234L, -987654321L };
    private static final int PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;
    private static final int LANE_CENTRE = 3;

    private static List<DistrictPos> districtsOf(DaedalusTheme theme)
    {
        var found = new ArrayList<DistrictPos>();
        for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS && found.size() < PER_THEME; z++)
        {
            for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS && found.size() < PER_THEME; x++)
            {
                var pos = new DistrictPos(x, z);
                if (DaedalusTheme.at(pos) == theme)
                    found.add(pos);
            }
        }
        return found;
    }

    // ---------------------------------------------------------------------------------------------
    // The clock
    // ---------------------------------------------------------------------------------------------

    @Test
    void aCycleWarnsThenDropsARowAtATime_holdsShut_risesSlower_andStandsOpen()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            for (int rows = 3; rows <= 4; rows++)
            {
                var clock = new BulkheadClock(seed * 7919, rows);
                long start = 0;
                while (clock.phase(start) != BulkheadClock.Phase.CLOSING || clock.phase(start - 1) != BulkheadClock.Phase.WARNING)
                    start++;

                var order = new ArrayList<BulkheadClock.Phase>();
                int shut = 0;
                int open = 0;
                int warning = 0;
                int previousRows = 0;
                long time = start;
                do
                {
                    var phase = clock.phase(time);
                    if (order.isEmpty() || order.getLast() != phase)
                        order.add(phase);
                    int down = clock.rowsDown(time);
                    assertThat(down).isBetween(0, rows);
                    switch (phase)
                    {
                        case CLOSING -> assertThat(down).as("closing at %d", time).isBetween(previousRows, previousRows + 1);
                        case SHUT -> assertThat(down).isEqualTo(rows);
                        case OPENING -> assertThat(down).as("opening at %d", time).isBetween(previousRows - 1, previousRows).isLessThan(rows);
                        case OPEN, WARNING -> assertThat(down).isZero();
                    }
                    if (phase == BulkheadClock.Phase.CLOSING || phase == BulkheadClock.Phase.SHUT)
                        shut++;
                    else
                        open++;
                    if (phase == BulkheadClock.Phase.WARNING)
                        warning++;
                    previousRows = down;
                    time++;
                }
                while (clock.phase(time) != BulkheadClock.Phase.CLOSING || clock.phase(time - 1) != BulkheadClock.Phase.WARNING);

                assertThat(order).containsExactly(BulkheadClock.Phase.CLOSING, BulkheadClock.Phase.SHUT, BulkheadClock.Phase.OPENING,
                        BulkheadClock.Phase.OPEN, BulkheadClock.Phase.WARNING);
                assertThat(shut).isBetween(BulkheadClock.SHUT_MIN, BulkheadClock.SHUT_MAX);
                assertThat(open).isBetween(BulkheadClock.OPEN_MIN, BulkheadClock.OPEN_MAX);
                assertThat(warning).isEqualTo(BulkheadClock.WARNING_TICKS);
                assertThat(clock.rowsDown(start + (long) rows * BulkheadClock.LOWER_TICKS - 1)).as("fully down once it has dropped").isEqualTo(rows);
            }
        }
    }

    @Test
    void theNextOpeningIsWhereThePlateStartsToRise()
    {
        var clock = new BulkheadClock(42, 4);
        for (long time = 0; time < 4000; time += 37)
        {
            long opening = clock.nextOpening(time);
            assertThat(opening).isGreaterThanOrEqualTo(time);
            assertThat(clock.phase(opening)).isEqualTo(BulkheadClock.Phase.OPENING);
            assertThat(clock.phase(opening - 1)).isEqualTo(BulkheadClock.Phase.SHUT);
        }
    }

    @Test
    void aBurstWhileRisingEndsWithThatOpening()
    {
        var clock = new BulkheadClock(42, 4);
        for (long time = 0; time < 4000; time++)
        {
            long end = clock.burstEnd(time);
            // It ends as an opening does, with no row left to drop again
            assertThat(clock.phase(end - 1)).isEqualTo(BulkheadClock.Phase.OPENING);
            assertThat(clock.phase(end)).isIn(BulkheadClock.Phase.OPEN, BulkheadClock.Phase.WARNING);
            assertThat(clock.rowsDown(end)).isZero();
            if (clock.phase(time) == BulkheadClock.Phase.OPENING)
                // So the next closure still comes
                assertThat(end).isLessThan(clock.nextOpening(time));
            else
                // Through the opening it comes to next, and no further
                assertThat(end).isEqualTo(clock.nextOpening(time) + 4L * BulkheadClock.RAISE_TICKS);
        }
    }

    @Test
    void shiftingTheClockStartsThePhaseAskedFor()
    {
        for (int rows = 2; rows <= DaedalusBulkheads.MOST_ROWS; rows++)
        {
            var clock = new BulkheadClock(rows * 977L, rows);
            for (long time = 0; time < 3000; time += 211)
            {
                for (var phase : BulkheadClock.Phase.values())
                {
                    long shifted = time + clock.shiftTo(time, phase);
                    assertThat(clock.phase(shifted)).as("%s at %d", phase, time).isEqualTo(phase);
                    assertThat(clock.phase(shifted - 1)).as("%s at %d", phase, time).isNotEqualTo(phase);
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Which doorways
    // ---------------------------------------------------------------------------------------------

    @Test
    void aboutOneRoomDoorwayInEightTakesABulkhead_inARoomWithPlainDoors()
    {
        int candidates = 0;
        int chosen = 0;
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var bulkheads = plan.bulkheads().all();
                    candidates += DaedalusBulkheads.candidates(plan).size();
                    chosen += bulkheads.size();
                    for (var bulkhead : bulkheads)
                    {
                        assertThat(plan.kind(bulkhead.i(), bulkhead.k(), bulkhead.j())).isEqualTo(DistrictPlan.ROOM);
                        assertThat(DaedalusBulkheads.SHAPES).contains(plan.room(bulkhead.i(), bulkhead.k(), bulkhead.j()).shape());
                        assertThat(plan.isOpen(bulkhead.i(), bulkhead.k(), bulkhead.j(), bulkhead.direction())).isTrue();
                    }
                }
            }
        }
        double share = chosen / (double) candidates;
        System.out.println("[Bulkheads] " + chosen + " of " + candidates + " room doorways, " + String.format("%.3f", share));
        assertThat(share).isBetween(0.07, 1.0 / DaedalusBulkheads.ODDS + 0.02);
    }

    /**
     * Every doorway a bulkhead closes is cut where the painter cuts it, under a solid lintel, and with every bulkhead shut a player can still walk from
     * any bridge to any other and down to the hatch.
     */
    @Test
    void everyBridgeAndTheHatchStayInReachWithEveryBulkheadShut()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme))
                {
                    var plan = DistrictPlanner.generate(seed, pos);
                    var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
                    canvas.reset(pos.originX(), pos.originZ());
                    DistrictPainter.paint(plan, canvas);
                    String where = theme + " " + pos + " seed " + seed;

                    var bulkheads = plan.bulkheads();
                    for (var bulkhead : bulkheads.all())
                    {
                        var shut = new ArrayList<int[]>();
                        bulkheads.forEachColumn(bulkhead, (x, z, floorY, middle) ->
                        {
                            int rows = DaedalusBulkheads.openRows(canvas, x, floorY, z);
                            assertThat(rows).as("rows of the doorway at %d %d %d in %s", x, floorY, z, where).isBetween(2, DaedalusBulkheads.MOST_ROWS);
                            assertThat(canvas.get(x, floorY, z).isPassable()).as("floor under %d %d in %s", x, z, where).isFalse();
                            shut.add(new int[] { x, floorY, z, rows });
                        });
                        for (var column : shut)
                            canvas.fill(column[0], column[1] + 1, column[2], column[0], column[1] + column[3], column[2], DaedalusMaterial.WALL);
                    }

                    var walker = new DaedalusWalker(canvas);
                    var first = plan.landings().getFirst();
                    int[] start = landingPosition(plan, first);
                    walker.walkFrom(start[0], start[1], start[2]);
                    for (var landing : plan.landings())
                    {
                        int[] at = landingPosition(plan, landing);
                        assertThat(walker.hasReached(at[0], at[1], at[2])).as("landing %s with %d bulkheads shut in %s", landing, bulkheads.all().size(), where).isTrue();
                    }
                    for (var room : plan.rooms())
                    {
                        if (room.shape() != RoomShape.HATCH)
                            continue;
                        int x = pos.originX();
                        int z = pos.originZ();
                        assertThat(walker.hasReachedWithin(x + room.minI() * DistrictPos.CELL, DistrictPos.floorY(room.minK()), z + room.minJ() * DistrictPos.CELL,
                                x + room.maxI() * DistrictPos.CELL + 7, DistrictPos.floorY(room.maxK()) + 7, z + room.maxJ() * DistrictPos.CELL + 7))
                                .as("the hatch room with every bulkhead shut in %s", where).isTrue();
                    }
                }
            }
        }
    }

    private static int[] landingPosition(DistrictPlan plan, DistrictPlan.Landing landing)
    {
        int along = landing.direction() == Compass.NORTH || landing.direction() == Compass.WEST ? 0 : DistrictPos.CELL - 1;
        int localX = Compass.isAlongX(landing.direction()) ? along : LANE_CENTRE;
        int localZ = Compass.isAlongX(landing.direction()) ? LANE_CENTRE : along;
        return new int[] {
                plan.pos.originX() + landing.i() * DistrictPos.CELL + localX,
                DistrictPos.floorY(landing.k()) + 1,
                plan.pos.originZ() + landing.j() * DistrictPos.CELL + localZ };
    }
}
