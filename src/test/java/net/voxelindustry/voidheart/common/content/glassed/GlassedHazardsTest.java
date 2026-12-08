package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.glassed.SandfallCycle.Phase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;

import static org.assertj.core.api.Assertions.assertThat;

class GlassedHazardsTest
{
    private static final int SAMPLES = 300;

    private static long seedAt(int index)
    {
        return SandfallCycle.seed(new BlockPos(index * 7, 60 + index % 11, -index * 3));
    }

    @Test
    void sandfall_pours_thenDries_thenTrickles()
    {
        for (int index = 0; index < SAMPLES; index++)
        {
            long seed = seedAt(index);
            var order = new ArrayList<Phase>();
            var ticks = new EnumMap<Phase, Integer>(Phase.class);
            long start = -SandfallCycle.ticksIntoCycle(seed, 0);
            for (long time = start; time < start + SandfallCycle.period(seed); time++)
            {
                var phase = SandfallCycle.phase(seed, time);
                ticks.merge(phase, 1, Integer::sum);
                if (order.isEmpty() || order.getLast() != phase)
                    order.add(phase);
            }

            assertThat(order).containsExactly(Phase.POURING, Phase.DRY, Phase.TRICKLE);
            assertThat(ticks.get(Phase.POURING)).isEqualTo(SandfallCycle.POUR_TICKS);
            assertThat(ticks.get(Phase.TRICKLE)).isEqualTo(SandfallCycle.TRICKLE_TICKS);
            assertThat(ticks.get(Phase.DRY)).isBetween(SandfallCycle.MIN_DRY_TICKS, SandfallCycle.MIN_DRY_TICKS + SandfallCycle.DRY_SPREAD_TICKS - 1);
        }
    }

    @Test
    void sandfall_sheetFalls_fillsTheDrop_andFallsAway_beforeTheNextTrickle()
    {
        for (int index = 0; index < SAMPLES; index++)
        {
            long seed = seedAt(index);
            long start = -SandfallCycle.ticksIntoCycle(seed, 0);
            float length = SandfallCycle.MAX_LENGTH;

            assertThat(SandfallCycle.sheet(seed, start, 0, length)).isNull();
            assertThat(SandfallCycle.sheet(seed, start + 5, 0, length)).containsExactly(0, 5 * SandfallCycle.FALL_SPEED);
            assertThat(SandfallCycle.sheet(seed, start + SandfallCycle.POUR_TICKS - 1, 0, length)).containsExactly(0, length);

            float[] falling = SandfallCycle.sheet(seed, start + SandfallCycle.POUR_TICKS + 10, 0, length);
            assertThat(falling[0]).isGreaterThan(0);
            assertThat(falling[1]).isEqualTo(length);

            long gone = start + SandfallCycle.POUR_TICKS + (long) Math.ceil(length / SandfallCycle.FALL_SPEED);
            for (long time = gone; time < start + SandfallCycle.period(seed); time++)
                assertThat(SandfallCycle.sheet(seed, time, 0, length)).isNull();
        }
    }

    @Test
    void sinkingSand_takesThreeSecondsABlock_andStopsAtThePatchBottom()
    {
        double depth = 0;
        for (int tick = 0; tick < 60; tick++)
            depth = SinkingSand.sink(depth, 3);
        assertThat(depth).isCloseTo(1, org.assertj.core.data.Offset.offset(1e-9));

        for (int tick = 0; tick < 1000; tick++)
            depth = SinkingSand.sink(depth, 3);
        assertThat(depth).isEqualTo(3);
    }

    @Test
    void sinkingSand_aJumpEveryHalfSecond_climbsOutFromTwoDeep_inAFewTries()
    {
        double depth = 2;
        int jumps = 0;
        // Out once the floor is within a step of the edge
        while (depth > 0.6 && jumps < 20)
        {
            depth = SinkingSand.jump(depth);
            jumps++;
            for (int tick = 0; tick < 10; tick++)
                depth = SinkingSand.sink(depth, 3);
        }
        assertThat(jumps).isBetween(3, 6);
    }

    @Test
    void sinkingSand_floor_neverRisesAboveTheFeet()
    {
        assertThat(SinkingSand.floorInBlock(65, 0, 64, 65)).isEqualTo(1);
        assertThat(SinkingSand.floorInBlock(65, 0.25, 64, 65)).isEqualTo(0.75);
        // Mid hop, after the jump lifted the floor
        assertThat(SinkingSand.floorInBlock(65, 0.25, 64, 64.5)).isEqualTo(0.5);
        assertThat(SinkingSand.floorInBlock(65, 1.5, 64, 63.5)).isEqualTo(0);
        assertThat(SinkingSand.floorInBlock(65, 1.5, 63, 63.5)).isEqualTo(0.5);
    }

    @Test
    void brittleGlass_cracksForFifteenTicks_thenBreaks()
    {
        var stage = BrittleGlassStage.WHOLE.next(false, false);
        int ticks = 0;
        while (stage != BrittleGlassStage.BROKEN)
        {
            assertThat(stage.bearsWeight()).isTrue();
            ticks += stage.delay();
            stage = stage.next(false, false);
        }
        assertThat(ticks).isEqualTo(15);
        assertThat(stage.bearsWeight()).isFalse();
    }

    @Test
    void brittleGlass_mendsOnlyBesideWholeGlass_andNeverOverACreature()
    {
        assertThat(BrittleGlassStage.BROKEN.next(false, false)).isEqualTo(BrittleGlassStage.BROKEN);
        assertThat(BrittleGlassStage.BROKEN.next(true, false)).isEqualTo(BrittleGlassStage.MENDING_1);
        assertThat(BrittleGlassStage.MENDING_3.next(true, true)).isEqualTo(BrittleGlassStage.MENDING_3);
        assertThat(BrittleGlassStage.MENDING_3.next(true, false)).isEqualTo(BrittleGlassStage.WHOLE);
        assertThat(BrittleGlassStage.MENDING_2.bearsWeight()).isFalse();
    }

    /**
     * A line of broken cells along a wall mends one cell a ring, each waiting for the one before it to close: four cells take about three minutes.
     */
    @Test
    void brittleGlass_aPatch_closesFromTheRimInward_inAboutThreeMinutes()
    {
        int cells = 4;
        var stages = new BrittleGlassStage[cells];
        java.util.Arrays.fill(stages, BrittleGlassStage.BROKEN);
        int ticks = 0;
        while (stages[cells - 1] != BrittleGlassStage.WHOLE)
        {
            ticks += BrittleGlassStage.MEND_STEP_TICKS;
            var next = stages.clone();
            for (int cell = 0; cell < cells; cell++)
            {
                boolean besideWhole = cell == 0 || stages[cell - 1] == BrittleGlassStage.WHOLE;
                next[cell] = stages[cell] == BrittleGlassStage.WHOLE ? BrittleGlassStage.WHOLE : stages[cell].next(besideWhole, false);
            }
            stages = next;
        }
        assertThat(ticks / 20).isBetween(150, 210);
    }
}
