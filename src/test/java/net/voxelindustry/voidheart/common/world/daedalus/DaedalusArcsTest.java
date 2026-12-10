package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusArcsTest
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
    // Where the collars are set
    // ---------------------------------------------------------------------------------------------

    @Test
    void everyCollar_bandsAColumn_overItsPlinth_withAnOpenAisleBetween()
    {
        int pairs = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.GALLERY))
            {
                var plan = DistrictPlans.get(seed, pos);
                var canvas = painted(plan);
                assertThat(DaedalusArcs.of(plan)).isEqualTo(plan.arcs());
                for (var pair : plan.arcs())
                {
                    pairs++;
                    int[] leads = { 0 };
                    pair.forEachCollar((x, y, z, lead) ->
                    {
                        if (lead)
                            leads[0]++;
                        assertThat(canvas.get(x, y, z)).as("the collar at %d %d %d of %s", x, y, z, pair).isEqualTo(DaedalusMaterial.COLUMN);
                        assertThat(canvas.get(x, y - 1, z)).as("the plinth under %d %d %d", x, y, z).isEqualTo(DaedalusMaterial.TRIM);
                        assertThat(canvas.get(x, y - DaedalusArcs.COLLAR_HEIGHT, z).isPassable()).isFalse();
                    });
                    assertThat(leads[0]).isEqualTo(1);
                    int[] aisle = pair.aisle();
                    for (int y = aisle[1]; y <= aisle[4]; y++)
                    {
                        for (int z = aisle[2]; z <= aisle[5]; z++)
                        {
                            for (int x = aisle[0]; x <= aisle[3]; x++)
                            {
                                // A runner may lie down it
                                var open = y == aisle[1] ? new DaedalusMaterial[] { DaedalusMaterial.AIR, DaedalusMaterial.CARPET } : new DaedalusMaterial[] { DaedalusMaterial.AIR };
                                assertThat(canvas.get(x, y, z)).as("the aisle of %s at %d %d %d", pair, x, y, z).isIn((Object[]) open);
                                assertThat(canvas.isKeptClear(x, y, z)).isTrue();
                            }
                        }
                    }
                    // Its floor is walked on, so the arc crosses a way through the hall
                    for (int z = aisle[2]; z <= aisle[5]; z++)
                    {
                        for (int x = aisle[0]; x <= aisle[3]; x++)
                            assertThat(canvas.get(x, aisle[1] - 1, z).isPassable()).as("the aisle's floor at %d %d", x, z).isFalse();
                    }
                }
            }
        }
        assertThat(pairs).isGreaterThan(60);
    }

    @Test
    void aColumn_belongsToOnePairAtMost_andEveryColonnadeWithNeighbouringColumnsHasOne()
    {
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.GALLERY))
            {
                var plan = DistrictPlans.get(seed, pos);
                var columns = new HashSet<Long>();
                for (var pair : plan.arcs())
                {
                    assertThat(columns.add(key(pair.x(), pair.y(), pair.z()))).as("the first column of %s", pair).isTrue();
                    assertThat(columns.add(key(pair.partnerX(), pair.y(), pair.partnerZ()))).as("the second column of %s", pair).isTrue();
                }
                for (var room : plan.rooms())
                {
                    if (room.shape() != RoomShape.COLONNADE || (room.cellsWide() - 1) * (room.cellsDeep() - 1) < 2)
                        continue;
                    int y = DistrictPos.floorY(room.minK()) + DaedalusArcs.COLLAR_HEIGHT;
                    int minX = plan.pos.originX() + room.minI() * DistrictPos.CELL, maxX = plan.pos.originX() + (room.maxI() + 1) * DistrictPos.CELL;
                    int minZ = plan.pos.originZ() + room.minJ() * DistrictPos.CELL, maxZ = plan.pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL;
                    assertThat(plan.arcs()).as("the arcs of the colonnade %s", room)
                            .anyMatch(pair -> pair.y() == y && pair.x() >= minX && pair.x() < maxX && pair.z() >= minZ && pair.z() < maxZ);
                }
            }
        }
    }

    @Test
    void onlyGalleries_haveArcs()
    {
        for (var theme : DaedalusTheme.values())
        {
            if (theme == DaedalusTheme.GALLERY)
                continue;
            for (var pos : districtsOf(theme))
                assertThat(DistrictPlans.get(SEEDS[0], pos).arcs()).as("the arcs of a %s", theme).isEmpty();
        }
    }

    @Test
    void noMob_isSetToStandInAnAisle()
    {
        var plan = DistrictPlans.get(SEEDS[0], districtsOf(DaedalusTheme.GALLERY).getFirst());
        var canvas = painted(plan);
        var pair = plan.arcs().getFirst();
        int[] aisle = pair.aisle();
        for (int z = aisle[2]; z <= aisle[5]; z++)
        {
            for (int x = aisle[0]; x <= aisle[3]; x++)
                assertThat(DaedalusMobSpots.canStand(canvas, x, aisle[1], z, 0, 2)).as("standing in the aisle at %d %d", x, z).isFalse();
        }
        // Beside it, out on the hall's floor, a mob still finds room
        int besideX = pair.alongX() ? aisle[0] + 2 : aisle[0] - 3;
        int besideZ = pair.alongX() ? aisle[2] - 3 : aisle[2] + 2;
        assertThat(DaedalusMobSpots.canStand(canvas, besideX, aisle[1], besideZ, 0, 2)).isTrue();
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) y & 0xFFF) << 26 | ((long) z & 0x3FFFFFF);
    }

    // ---------------------------------------------------------------------------------------------
    // Its clock
    // ---------------------------------------------------------------------------------------------

    @Test
    void itRests_thenCharges_thenArcs_forTheirTimes()
    {
        var cycle = new ArcCycle(ArcCycle.seed(10, 20, 30));
        var counts = new int[ArcCycle.Phase.values().length];
        ArcCycle.Phase previous = cycle.phase(0);
        int changes = 0;
        for (long t = 0; t < cycle.period(); t++)
        {
            var phase = cycle.phase(t);
            counts[phase.ordinal()]++;
            if (phase != previous)
            {
                changes++;
                assertThat(phase.ordinal()).as("the phase after %s", previous).isEqualTo((previous.ordinal() + 1) % counts.length);
            }
            previous = phase;
        }
        assertThat(changes).isBetween(2, 3);
        assertThat(counts[ArcCycle.Phase.CHARGE.ordinal()]).isEqualTo(ArcCycle.CHARGE_TICKS);
        assertThat(counts[ArcCycle.Phase.ARC.ordinal()]).isEqualTo(ArcCycle.ARC_TICKS);
        assertThat(counts[ArcCycle.Phase.REST.ordinal()]).isBetween(ArcCycle.REST_MIN, ArcCycle.REST_MAX);
    }

    @Test
    void shifting_startsTheAskedPhaseNow()
    {
        var cycle = new ArcCycle(ArcCycle.seed(-3, 9, 77));
        for (var phase : ArcCycle.Phase.values())
        {
            for (long now : new long[] { 0, 1234, 98765 })
            {
                long shift = cycle.shiftTo(now, phase);
                assertThat(cycle.phase(now + shift)).isEqualTo(phase);
                if (shift > 0 || cycle.phase(now - 1) != phase)
                    assertThat(cycle.phase(now + shift - 1)).isNotEqualTo(phase);
            }
        }
    }

    @Test
    void skippingToTheNextArc_startsANewTurn()
    {
        var cycle = new ArcCycle(ArcCycle.seed(5, 14, -40));
        long now = 0;
        while (cycle.phase(now) != ArcCycle.Phase.ARC)
            now++;
        now += 3;
        long next = now + cycle.shiftTo(now, ArcCycle.Phase.ARC);
        assertThat(cycle.phase(next)).isEqualTo(ArcCycle.Phase.ARC);
        assertThat(cycle.turn(next)).isEqualTo(cycle.turn(now) + 1);
        assertThat(cycle.turn(now - 3)).as("one arc is one turn").isEqualTo(cycle.turn(now + ArcCycle.ARC_TICKS - 4));
    }

    @Test
    void pairsWithTheirOwnSeeds_keepTheirOwnTime()
    {
        var periods = new HashSet<Integer>();
        for (int x = 0; x < 20; x++)
            periods.add(new ArcCycle(ArcCycle.seed(x * 8 - 1, 18, 7)).period());
        assertThat(periods.size()).isGreaterThan(5);
    }

    // ---------------------------------------------------------------------------------------------
    // What it strikes
    // ---------------------------------------------------------------------------------------------

    private static AABB body(double x, double feet, double z)
    {
        return new AABB(x - 0.3, feet, z - 0.3, x + 0.3, feet + 1.8, z + 0.3);
    }

    @Test
    void itStrikes_whateverStandsInTheAisle_andMetalWithinReachOfItsLine()
    {
        // Columns at x 0..1 and 8..9, z 0..1, collars at y 12 over a floor at 10
        int y = 12, floor = y - DaedalusArcs.COLLAR_HEIGHT;
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 1, 1), false)).as("standing in the aisle").isTrue();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 1, 1), true)).isTrue();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 1, 3), false)).as("plain, beside the aisle").isFalse();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 1, 3), true)).as("in metal, beside the aisle").isTrue();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 1, 4.6), true)).as("in metal, out of reach").isFalse();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(-2, floor + 1, 1), true)).as("in metal, behind the first column").isFalse();
        assertThat(ArcCycle.strikes(0, y, 0, true, body(5, floor + 5, 1), false)).as("high over the aisle").isFalse();
        // Beside the first column, near the line's end: within reach at its corner, which a box grown only sideways missed
        var besideTheColumn = new AABB(0.7, 11, 2.7, 1.3, 12.8, 3.3);
        assertThat(ArcCycle.strikes(0, y, 0, true, besideTheColumn, true)).as("in metal, beside the first column's face").isTrue();
        // The same pair turned along z
        assertThat(ArcCycle.strikes(0, y, 0, false, body(1, floor + 1, 5), false)).isTrue();
        assertThat(ArcCycle.strikes(0, y, 0, false, body(3, floor + 1, 5), true)).isTrue();
        assertThat(ArcCycle.strikes(0, y, 0, false, body(3, floor + 1, 5), false)).isFalse();
    }

    @Test
    void theArc_runsFromFaceToFace_atTheCollarsMiddle()
    {
        var from = ArcCycle.from(0, 12, 0, true);
        var to = ArcCycle.to(0, 12, 0, true);
        assertThat(from.x).isEqualTo(DaedalusArcs.COLUMN_WIDTH);
        assertThat(to.x).isEqualTo(DistrictPos.CELL);
        assertThat(from.y).isEqualTo(12.5);
        assertThat(from.z).isEqualTo(1);
        assertThat(ArcCycle.nearestOnLine(from, to, new net.minecraft.world.phys.Vec3(5, 11, 4))).isEqualTo(new net.minecraft.world.phys.Vec3(5, 12.5, 1));
    }
}
