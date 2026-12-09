package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusStacksTest
{
    private static final long[] SEEDS = { 1234L, -987654321L };
    private static final int PER_THEME = 4;
    private static final int SEARCH_RADIUS = 30;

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

    private static DaedalusCanvas painted(DistrictPlan plan)
    {
        var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
        canvas.reset(plan.pos.originX(), plan.pos.originZ());
        DistrictPainter.paint(plan, canvas);
        return canvas;
    }

    // ---------------------------------------------------------------------------------------------
    // Where the bays are
    // ---------------------------------------------------------------------------------------------

    @Test
    void everyBay_isCarriagesAroundOneOpenAisle_overSolidFloor_keptClear()
    {
        int bays = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.ARCHIVE))
            {
                var plan = DistrictPlans.get(seed, pos);
                var canvas = painted(plan);
                assertThat(DaedalusStacks.of(plan)).isEqualTo(plan.stacks());
                for (var bay : plan.stacks())
                {
                    bays++;
                    assertThat(bay.carriages()).isGreaterThanOrEqualTo(3);
                    assertThat(bay.isAisle(bay.aisle())).isTrue();
                    assertThat(bay.length()).isGreaterThanOrEqualTo(DaedalusStacks.MIN_LENGTH);
                    for (int along = 0; along < bay.length(); along++)
                    {
                        for (int across = 0; across < bay.width(); across++)
                        {
                            int x = bay.worldX(across, along);
                            int z = bay.worldZ(across, along);
                            boolean carriage = bay.carriageAt(across, bay.aisle()) >= 0;
                            assertThat(canvas.get(x, bay.y() - 1, z).isPassable()).as("the floor under %s at %d %d", bay, x, z).isFalse();
                            for (int up = 0; up < DaedalusStacks.HEIGHT; up++)
                            {
                                var expected = !carriage ? DaedalusMaterial.AIR : up == DaedalusStacks.HEIGHT - 1 ? DaedalusMaterial.TRIM : DaedalusMaterial.SHELF;
                                assertThat(canvas.get(x, bay.y() + up, z)).as("%s at %d %d %d", bay, x, bay.y() + up, z).isEqualTo(expected);
                                assertThat(canvas.isKeptClear(x, bay.y() + up, z)).isTrue();
                            }
                        }
                    }
                    // Past both ends there is floor to land on and room to stand, the width of the bay
                    for (int along : new int[] { -2, -1, bay.length(), bay.length() + 1 })
                    {
                        for (int across = 0; across < bay.width(); across++)
                        {
                            int x = bay.worldX(across, along);
                            int z = bay.worldZ(across, along);
                            assertThat(canvas.get(x, bay.y() - 1, z).isPassable()).as("the floor past %s at %d %d", bay, x, z).isFalse();
                            assertThat(canvas.get(x, bay.y(), z)).as("past %s at %d %d", bay, x, z).isIn(DaedalusMaterial.AIR, DaedalusMaterial.CARPET);
                            assertThat(canvas.get(x, bay.y() + 1, z)).as("over the floor past %s at %d %d", bay, x, z).isEqualTo(DaedalusMaterial.AIR);
                            assertThat(canvas.isKeptClear(x, bay.y(), z)).isTrue();
                        }
                    }
                    // Nothing hangs over the carriages, unless they stand under the top of the world
                    for (int along = 0; along < bay.length() && bay.y() + DaedalusStacks.HEIGHT < DistrictPos.TOP_Y; along++)
                    {
                        for (int across = 0; across < bay.width(); across++)
                            assertThat(canvas.get(bay.worldX(across, along), bay.y() + DaedalusStacks.HEIGHT, bay.worldZ(across, along)).isPassable())
                                    .as("over %s at %d %d: %s", bay, across, along, canvas.get(bay.worldX(across, along), bay.y() + DaedalusStacks.HEIGHT, bay.worldZ(across, along))).isTrue();
                    }
                }
            }
        }
        assertThat(bays).isGreaterThan(8);
    }

    @Test
    void everySingleTierHallOfShelves_wideEnough_hasOneBay_andNoOtherThemeHasAny()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.ARCHIVE))
            {
                var plan = DistrictPlans.get(seed, pos);
                for (var room : plan.rooms())
                {
                    var bay = DaedalusStacks.inRoom(plan, room);
                    if (room.shape() != RoomShape.STACKS)
                    {
                        assertThat(bay).isNull();
                        continue;
                    }
                    boolean alongX = (room.variant() & 1) != 0;
                    int crossCells = alongX ? room.cellsDeep() : room.cellsWide();
                    if (room.minK() != room.maxK() || crossCells < 3)
                        assertThat(bay).as("the hall %s", room).isNull();
                    else if (bay != null)
                        assertThat(bay.alongX()).isEqualTo(alongX);
                }
            }
            for (var theme : DaedalusTheme.values())
            {
                if (theme == DaedalusTheme.ARCHIVE)
                    continue;
                for (var pos : districtsOf(theme))
                    assertThat(DistrictPlans.get(seed, pos).stacks()).isEmpty();
            }
        }
    }

    @Test
    void aBay_runsBetweenCrosswalks_andNeverOverOne()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.ARCHIVE))
            {
                for (var bay : DistrictPlans.get(seed, pos).stacks())
                {
                    int start = bay.alongX() ? bay.x() : bay.z();
                    for (int along = start; along < start + bay.length(); along++)
                        assertThat(DaedalusStacks.isCrosswalk(along)).isFalse();
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // How a bay rolls
    // ---------------------------------------------------------------------------------------------

    /** Which offsets across hold a carriage, while this aisle is open. */
    private static boolean[] packed(DaedalusStacks.Bay bay, int aisle)
    {
        var filled = new boolean[bay.width()];
        for (int carriage = 0; carriage < bay.carriages(); carriage++)
        {
            int low = DaedalusStacks.Bay.carriageAcross(carriage, aisle);
            for (int side = 0; side < DaedalusStacks.THICK; side++)
                filled[low + side] = true;
        }
        return filled;
    }

    @Test
    void aRoll_movesTheCarriagesBetweenTheAisles_aBlockAtATime_intoWhatIsLeftOfTheClosingAisle()
    {
        for (int carriages = 3; carriages <= 9; carriages++)
        {
            var bay = new DaedalusStacks.Bay(0, 2, 0, true, 10, carriages, 1);
            for (int from = 1; from < carriages; from++)
            {
                for (int to = 1; to < carriages; to++)
                {
                    if (to == from)
                        continue;
                    var filled = packed(bay, from);
                    for (int done = 0; done < DaedalusStacks.AISLE; done++)
                    {
                        var roll = DaedalusStacks.roll(from, to, done);
                        assertThat(roll.gapAfter()).isEqualTo(DaedalusStacks.AISLE - 1 - done);
                        for (int across = roll.gapLow(); across <= roll.gapHigh(); across++)
                            assertThat(filled[across]).as("the gap left at %d rolling %d to %d after %d", across, from, to, done).isFalse();
                        assertThat(roll.leading()).isBetween(roll.gapLow(), roll.gapHigh());
                        for (int across = roll.low(); across <= roll.high(); across++)
                            assertThat(filled[across]).as("the rolling carriages at %d", across).isTrue();
                        var next = new boolean[filled.length];
                        for (int across = 0; across < filled.length; across++)
                        {
                            if (filled[across] && (across < roll.low() || across > roll.high()))
                                next[across] = true;
                        }
                        for (int across = roll.low(); across <= roll.high(); across++)
                            next[across + roll.step()] = true;
                        filled = next;
                    }
                    assertThat(filled).as("rolling %d to %d of %d", from, to, carriages).isEqualTo(packed(bay, to));
                }
            }
        }
    }

    @Test
    void theEdgeCarriages_neverRoll()
    {
        var bay = new DaedalusStacks.Bay(0, 2, 0, false, 10, 7, 1);
        for (int from = 1; from < 7; from++)
        {
            for (int to = 1; to < 7; to++)
            {
                if (to == from)
                    continue;
                var roll = DaedalusStacks.roll(from, to, 0);
                assertThat(roll.low()).isGreaterThanOrEqualTo(DaedalusStacks.THICK);
                assertThat(roll.high()).isLessThan(bay.width() - DaedalusStacks.THICK);
            }
        }
    }

    @Test
    void aBody_isCrushedOnlyOnceItNoLongerFits()
    {
        var first = DaedalusStacks.roll(2, 3, 0);
        var second = DaedalusStacks.roll(2, 3, 1);
        var last = DaedalusStacks.roll(2, 3, 2);
        // A player
        assertThat(DaedalusStacks.crushes(first, 0.6)).isFalse();
        assertThat(DaedalusStacks.crushes(second, 0.6)).isFalse();
        assertThat(DaedalusStacks.crushes(last, 0.6)).isTrue();
        // A spider
        assertThat(DaedalusStacks.crushes(first, 1.4)).isFalse();
        assertThat(DaedalusStacks.crushes(second, 1.4)).isTrue();
        // Something filling the aisle
        assertThat(DaedalusStacks.crushes(first, 2.5)).isTrue();
    }

    @Test
    void aCrushedBody_landsInTheMiddleOfItsAisle_pastTheNearerEnd_onTheFloorKeptClear()
    {
        for (boolean alongX : new boolean[] { true, false })
        {
            var bay = new DaedalusStacks.Bay(100, 2, 200, alongX, 12, 5, 2);
            var roll = DaedalusStacks.roll(2, 3, 2);
            int[] zone = DaedalusStacks.zone(bay);
            for (double along : new double[] { 0.5, 3.2, 5.9, 6.1, 11.5 })
            {
                double x = alongX ? bay.x() + along : bay.x() + 4.5;
                double z = alongX ? bay.z() + 4.5 : bay.z() + along;
                double[] out = DaedalusStacks.pushedOut(bay, roll, x, z);
                int outX = (int) Math.floor(out[0]);
                int outZ = (int) Math.floor(out[1]);
                int landedAlong = bay.alongOf(outX, outZ);
                assertThat(landedAlong).isEqualTo(along < 6 ? -2 : bay.length() + 1);
                assertThat(bay.acrossOf(outX, outZ)).isBetween(roll.gapLow(), roll.gapHigh());
                assertThat(outX).isBetween(zone[0], zone[2]);
                assertThat(outZ).isBetween(zone[1], zone[3]);
            }
        }
    }

    @Test
    void theRails_lieUnderTheLead_andEveryFewBlocks()
    {
        var bay = new DaedalusStacks.Bay(0, 2, 0, true, 14, 5, 1);
        assertThat(bay.isRail(0)).isTrue();
        assertThat(bay.isRail(1)).isFalse();
        assertThat(bay.isRail(DaedalusStacks.RAIL_SPACING)).isTrue();
        assertThat(bay.isRail(-1)).isFalse();
        assertThat(bay.isRail(14)).isFalse();
        assertThat(bay.leadY()).isEqualTo(1);
    }
}
