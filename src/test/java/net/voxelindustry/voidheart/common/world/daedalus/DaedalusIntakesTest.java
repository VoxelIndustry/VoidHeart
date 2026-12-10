package net.voxelindustry.voidheart.common.world.daedalus;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DaedalusIntakesTest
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

    // ---------------------------------------------------------------------------------------------
    // The cycle
    // ---------------------------------------------------------------------------------------------

    @Test
    void aCycleRests_thenStirsForTwoSeconds_thenDraws()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            var cycle = new IntakeCycle(seed * 7919);
            long start = 0;
            while (cycle.phase(start) != IntakeCycle.Phase.REST || cycle.phase(start - 1) != IntakeCycle.Phase.DRAW)
                start++;
            var order = new ArrayList<IntakeCycle.Phase>();
            int[] lengths = new int[IntakeCycle.Phase.values().length];
            for (long time = start; time < start + cycle.period(); time++)
            {
                var phase = cycle.phase(time);
                if (order.isEmpty() || order.getLast() != phase)
                    order.add(phase);
                lengths[phase.ordinal()]++;
            }
            assertThat(order).containsExactly(IntakeCycle.Phase.REST, IntakeCycle.Phase.STIR, IntakeCycle.Phase.DRAW);
            assertThat(lengths[0]).isBetween(IntakeCycle.REST_MIN, IntakeCycle.REST_MAX);
            assertThat(lengths[1]).isEqualTo(IntakeCycle.STIR_TICKS);
            assertThat(lengths[2]).isBetween(IntakeCycle.DRAW_MIN, IntakeCycle.DRAW_MAX);
            assertThat(cycle.phase(start + cycle.period())).isEqualTo(IntakeCycle.Phase.REST);
        }
    }

    @Test
    void intakesSideBySide_keepTimesOfTheirOwn()
    {
        var phases = new HashSet<String>();
        for (int x = 0; x < 16; x++)
        {
            var cycle = new IntakeCycle(IntakeCycle.seed(x * 8 + 3, 17, 3));
            var sequence = new StringBuilder();
            for (long time = 0; time < 2000; time += 50)
                sequence.append(cycle.phase(time).ordinal());
            phases.add(sequence.toString());
        }
        assertThat(phases).hasSizeGreaterThan(12);
    }

    @Test
    void shiftingTheClock_startsThePhaseNow()
    {
        var cycle = new IntakeCycle(42);
        for (long time : new long[] { 0, 123, 4567, -89 })
        {
            for (var phase : IntakeCycle.Phase.values())
            {
                long shifted = time + cycle.shiftTo(time, phase);
                assertThat(cycle.phase(shifted)).isEqualTo(phase);
                assertThat(cycle.phase(shifted - 1)).isNotEqualTo(phase);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // The draw
    // ---------------------------------------------------------------------------------------------

    @Test
    void theDraw_pullsInAndDown_harderNearer()
    {
        var still = Vec3.ZERO;
        var near = IntakeCycle.drawn(still, 1.5, 4, 0);
        var far = IntakeCycle.drawn(still, 3, 4, 0);
        assertThat(near.x).isNegative();
        assertThat(near.y).isNegative();
        assertThat(near.x).isLessThan(far.x);
        assertThat(near.y).isLessThan(far.y);
        assertThat(far.x).isNegative();
        var diagonal = IntakeCycle.drawn(still, -2, 3, 2);
        assertThat(diagonal.x).isPositive();
        assertThat(diagonal.z).isNegative();
    }

    @Test
    void theDraw_leavesAloneWhatIsOutOfReach()
    {
        var motion = new Vec3(0.1, 0.2, -0.05);
        assertThat(IntakeCycle.drawn(motion, IntakeCycle.REACH, 2, 0)).isSameAs(motion);
        assertThat(IntakeCycle.drawn(motion, 3, 0, 3)).isSameAs(motion);
        assertThat(IntakeCycle.drawn(motion, 0, IntakeCycle.DEPTH + 0.1, 0)).isSameAs(motion);
        assertThat(IntakeCycle.drawn(motion, 0, -1, 0)).isSameAs(motion);
    }

    @Test
    void overTheGrate_nothingRises_evenSwimmingUp()
    {
        var swimmingUp = new Vec3(0, 0.3, 0);
        var held = IntakeCycle.drawn(swimmingUp, 0.2, 0.4, -0.1);
        assertThat(held.y).isNegative();
    }

    /**
     * A swimmer in water keeps a fifth of its speed each tick, so a steady pull and a steady stroke settle where they balance: a strong stroke gets away
     * from the edge of the draw but not from over the grate.
     */
    @Test
    void aStrongSwimmer_escapesTheEdge_butNotTheMiddle()
    {
        assertThat(escapes(3.2)).isTrue();
        assertThat(escapes(1.0)).isFalse();
    }

    private static boolean escapes(double from)
    {
        double stroke = 0.028;
        double x = from;
        var motion = Vec3.ZERO;
        for (int tick = 0; tick < 200; tick++)
        {
            motion = IntakeCycle.drawn(motion, x, 3, 0);
            motion = new Vec3((motion.x + stroke) * 0.9, 0, 0);
            x += motion.x;
            if (x >= IntakeCycle.REACH)
                return true;
        }
        return false;
    }

    // ---------------------------------------------------------------------------------------------
    // Where intakes lie
    // ---------------------------------------------------------------------------------------------

    @Test
    void everyFloodedRoom_hasAnIntake_inOpenWaterOverItsFloor()
    {
        int floods = 0;
        int intakes = 0;
        for (long seed : SEEDS)
        {
            for (var pos : districtsOf(DaedalusTheme.CISTERN))
            {
                var plan = DistrictPlans.get(seed, pos);
                var canvas = new DaedalusCanvas(DistrictPos.SIZE, DistrictPos.SIZE);
                canvas.reset(pos.originX(), pos.originZ());
                DistrictPainter.paint(plan, canvas);
                var found = plan.intakes();
                assertThat(DaedalusIntakes.of(plan)).isEqualTo(found);
                for (var room : plan.rooms())
                {
                    if (room.shape() != RoomShape.FLOOD)
                        continue;
                    floods++;
                    int minX = pos.originX() + room.minI() * DistrictPos.CELL;
                    int maxX = pos.originX() + (room.maxI() + 1) * DistrictPos.CELL;
                    int minZ = pos.originZ() + room.minJ() * DistrictPos.CELL;
                    int maxZ = pos.originZ() + (room.maxJ() + 1) * DistrictPos.CELL;
                    assertThat(found).as("intakes in the flooded room %s of %s", room, pos)
                            .anyMatch(intake -> intake.x() >= minX && intake.x() < maxX && intake.z() >= minZ && intake.z() < maxZ);
                }
                for (var intake : found)
                {
                    intakes++;
                    assertThat(canvas.get(intake.x(), intake.y(), intake.z()).isPassable()).as("the floor under %s", intake).isFalse();
                    int y = intake.y() + 1;
                    while (canvas.get(intake.x(), y, intake.z()) == DaedalusMaterial.WATER)
                        y++;
                    assertThat(y - intake.y() - 1).as("water over %s", intake).isGreaterThanOrEqualTo(DistrictPos.CELL - 1);
                    assertThat(canvas.get(intake.x(), y, intake.z())).as("over the water at %s, where nothing should cover it", intake).isEqualTo(DaedalusMaterial.AIR);
                    // Never under the causeway: at least one side of the grate's column lies open at the surface, the walkway at most on the other
                    int open = 0;
                    for (int d = -1; d <= 1; d += 2)
                    {
                        open += canvas.get(intake.x() + d, y - 1, intake.z()) == DaedalusMaterial.WATER ? 1 : 0;
                        open += canvas.get(intake.x(), y - 1, intake.z() + d) == DaedalusMaterial.WATER ? 1 : 0;
                    }
                    assertThat(open).as("open water round the surface over %s", intake).isGreaterThanOrEqualTo(2);
                }
            }
        }
        assertThat(floods).isGreaterThan(10);
        assertThat(intakes).isGreaterThan(floods);
    }

    @Test
    void onlyFloodedRoomsTakeIntakes()
    {
        for (long seed : SEEDS)
        {
            for (var theme : DaedalusTheme.values())
            {
                for (var pos : districtsOf(theme))
                {
                    var plan = DistrictPlans.get(seed, pos);
                    boolean flooded = false;
                    for (var room : plan.rooms())
                        flooded |= room.shape() == RoomShape.FLOOD;
                    if (!flooded)
                        assertThat(plan.intakes()).isEmpty();
                }
            }
        }
    }
}
