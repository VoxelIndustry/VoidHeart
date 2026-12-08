package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class GustCycleTest
{
    @Test
    void cycle_goesCalmThenWarnsThenBlows()
    {
        long seed = GustCycle.seed(new BlockPos(40, 70, -12));
        int period = GustCycle.period(seed);
        var phases = new StringBuilder();
        GustCycle.Phase last = null;
        int warning = 0;
        int blowing = 0;
        for (long time = 0; time < period; time++)
        {
            var phase = GustCycle.phase(seed, time);
            if (phase == GustCycle.Phase.WARNING)
                warning++;
            if (phase == GustCycle.Phase.BLOWING)
                blowing++;
            if (phase != last)
                phases.append(phase.name().charAt(0));
            last = phase;
        }
        assertThat(warning).isEqualTo(GustCycle.WARNING_TICKS);
        assertThat(blowing).isEqualTo(GustCycle.BLOWING_TICKS);
        assertThat(phases.toString()).matches("C?W?B?C?W?B?").containsSubsequence("C", "W", "B");
        assertThat(GustCycle.phase(seed, 7)).isEqualTo(GustCycle.phase(seed, 7 + period));
    }

    @Test
    void calm_lastsAboutEightSeconds()
    {
        for (int x = 0; x < 50; x++)
        {
            int period = GustCycle.period(GustCycle.seed(new BlockPos(x * 7, 64, x)));
            int calm = period - GustCycle.WARNING_TICKS - GustCycle.BLOWING_TICKS;
            assertThat(calm).isBetween(140, 180);
        }
    }

    @Test
    void ticksUntilBlowing_countsDownThroughTheWarning()
    {
        long seed = GustCycle.seed(new BlockPos(3, 90, 3));
        for (long time = 0; time < GustCycle.period(seed) * 2L; time++)
        {
            int until = GustCycle.ticksUntilBlowing(seed, time);
            var phase = GustCycle.phase(seed, time);
            if (phase == GustCycle.Phase.BLOWING)
                assertThat(until).isZero();
            else if (phase == GustCycle.Phase.WARNING)
                assertThat(until).isBetween(1, GustCycle.WARNING_TICKS);
            else
                assertThat(until).isGreaterThan(GustCycle.WARNING_TICKS);
            if (until > 0)
                assertThat(GustCycle.phase(seed, time + until)).isEqualTo(GustCycle.Phase.BLOWING);
        }
    }

    @Test
    void strength_buildsOverHalfASecond_holds_andDiesAtTheEnd()
    {
        long seed = GustCycle.seed(new BlockPos(-20, 64, 9));
        long start = 0;
        while (GustCycle.ticksUntilBlowing(seed, start) != 1)
            start++;
        start++;
        assertThat(GustCycle.strength(seed, start - 1)).isZero();
        assertThat(GustCycle.strength(seed, start)).isGreaterThan(0).isLessThan(0.5F);
        float previous = 0;
        for (int tick = 0; tick < GustCycle.SWELL_TICKS; tick++)
        {
            float strength = GustCycle.strength(seed, start + tick);
            assertThat(strength).isGreaterThanOrEqualTo(previous);
            previous = strength;
        }
        assertThat(GustCycle.strength(seed, start + GustCycle.SWELL_TICKS)).isEqualTo(1);
        assertThat(GustCycle.strength(seed, start + GustCycle.BLOWING_TICKS / 2)).isEqualTo(1);
        assertThat(GustCycle.strength(seed, start + GustCycle.BLOWING_TICKS - 1)).isGreaterThan(0).isLessThan(0.5F);
        assertThat(GustCycle.strength(seed, start + GustCycle.BLOWING_TICKS)).isZero();
    }

    @Test
    void neighbouringYokes_keepClocksOfTheirOwn()
    {
        var starts = new HashSet<Integer>();
        for (int x = 0; x < 8; x++)
        {
            long seed = GustCycle.seed(new BlockPos(x * 12, 64, 0));
            starts.add(GustCycle.ticksUntilBlowing(seed, 1000));
        }
        assertThat(starts).hasSizeGreaterThan(4);
    }
}
