package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class BreachCycleTest
{
    @Test
    void cycle_goesCalmThenWarnsThenBlows()
    {
        long seed = BreachCycle.seed(new BlockPos(12, 40, -7));
        int period = BreachCycle.period(seed);
        var phases = new StringBuilder();
        BreachCycle.Phase last = null;
        int blowing = 0;
        for (long time = 0; time < period; time++)
        {
            var phase = BreachCycle.phase(seed, time);
            if (phase == BreachCycle.Phase.BLOWING)
                blowing++;
            if (phase != last)
                phases.append(phase.name().charAt(0));
            last = phase;
        }
        assertThat(blowing).isEqualTo(BreachCycle.BLOWING_TICKS);
        assertThat(phases.toString()).matches("C?W?B?C?W?B?").containsSubsequence("C", "W", "B");
        assertThat(BreachCycle.phase(seed, 0)).isEqualTo(BreachCycle.phase(seed, period));
    }

    @Test
    void neighbouringBreaches_keepClocksOfTheirOwn()
    {
        var starts = new HashSet<Integer>();
        for (int x = 0; x < 8; x++)
        {
            long seed = BreachCycle.seed(new BlockPos(x, 64, 0));
            starts.add(BreachCycle.ticksIntoCycle(seed, 1000));
        }
        assertThat(starts).hasSizeGreaterThan(6);
    }

    @Test
    void strength_swellsBreathesAndDiesAway()
    {
        long seed = BreachCycle.seed(new BlockPos(3, 3, 3));
        long start = 500 + BreachCycle.ticksUntilBlowing(seed, 500);
        assertThat(BreachCycle.strength(seed, start - 1)).isZero();
        assertThat(BreachCycle.strength(seed, start)).isBetween(0.01F, 0.2F);
        assertThat(BreachCycle.strength(seed, start + BreachCycle.BLOWING_TICKS - 1)).isBetween(0.01F, 0.2F);

        float low = 1, high = 0;
        for (int tick = BreachCycle.SWELL_TICKS; tick < BreachCycle.BLOWING_TICKS - BreachCycle.SWELL_TICKS; tick++)
        {
            float strength = BreachCycle.strength(seed, start + tick);
            low = Math.min(low, strength);
            high = Math.max(high, strength);
        }
        assertThat(high).isGreaterThan(0.95F);
        assertThat(low).isBetween(BreachCycle.BREATH_LOW - 0.01F, BreachCycle.BREATH_LOW + 0.1F);
        assertThat(BreachCycle.ticksUntilBlowing(seed, start + 5)).isZero();
    }
}
