package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ThroneSightTest
{
    private static final double EYE_X = 0;
    private static final double EYE_Z = -500;

    @Test
    void theLightCrossesTheDominionOncePerPeriodThenLiesDark()
    {
        assertThat(ThroneSight.bearing(0, 0)).isCloseTo(-ThroneSight.LIMIT, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(ThroneSight.bearing(ThroneSight.SWEEP - 1e-6, 0)).isCloseTo(ThroneSight.LIMIT, org.assertj.core.data.Offset.offset(1e-4));
        assertThat(ThroneSight.bearing(ThroneSight.SWEEP + 1, 0)).isNaN();
        assertThat(ThroneSight.bearing(ThroneSight.PERIOD - 1, 0)).isNaN();
        // The next pass runs back the other way
        assertThat(ThroneSight.bearing(ThroneSight.PERIOD, 0)).isCloseTo(ThroneSight.LIMIT, org.assertj.core.data.Offset.offset(1e-9));
        // Never so fast between ticks that it skips over someone
        for (int tick = 0; tick + 1 < ThroneSight.SWEEP; tick++)
            assertThat(Math.abs(ThroneSight.bearing(tick + 1, 0) - ThroneSight.bearing(tick, 0))).isLessThan(ThroneSight.HALF_WIDTH * ThroneSight.SNEAK_SHARE * 2);
    }

    @Test
    void itCatchesThoseOutUnderTheSkyInItsPath()
    {
        double x = 120;
        double z = -100;
        int passing = passingTick(x, z);
        assertThat(passing).isNotNegative();
        assertThat(ThroneSight.catches(passing, 0, EYE_X, EYE_Z, x, z, true, false)).isTrue();
        assertThat(ThroneSight.catches(passing, 0, EYE_X, EYE_Z, x, z, false, false)).as("under cover").isFalse();
        assertThat(ThroneSight.catches(passing + ThroneSight.SWEEP, 0, EYE_X, EYE_Z, x, z, true, false)).as("while dark").isFalse();
        // Behind the eye, inland of the citadel, it never looks
        assertThat(ThroneSight.catches(passing, 0, EYE_X, EYE_Z, x, EYE_Z - 50, true, false)).isFalse();
    }

    @Test
    void sneakingNarrowsWhatItCatches()
    {
        double x = 200;
        double z = -60;
        int caughtStanding = 0;
        int caughtSneaking = 0;
        for (int tick = 0; tick < ThroneSight.SWEEP; tick++)
        {
            if (ThroneSight.catches(tick, 0, EYE_X, EYE_Z, x, z, true, false))
                caughtStanding++;
            if (ThroneSight.catches(tick, 0, EYE_X, EYE_Z, x, z, true, true))
                caughtSneaking++;
        }
        assertThat(caughtStanding).isPositive();
        assertThat(caughtSneaking).isPositive().isLessThan(caughtStanding);
    }

    @Test
    void anyoneInTheAirIsInSight()
    {
        assertThat(ThroneSight.inTheAir(1.2, false)).as("a jump").isFalse();
        assertThat(ThroneSight.inTheAir(ThroneSight.AIR_HEIGHT + 1, false)).isTrue();
        assertThat(ThroneSight.inTheAir(0, true)).as("flying low").isTrue();
    }

    @Test
    void aShiftStartsAPassAtOnce()
    {
        long now = 12_345;
        long shift = Math.floorMod(-now, (long) ThroneSight.PERIOD);
        assertThat(ThroneSight.progress(now, shift)).isZero();
    }

    private static int passingTick(double x, double z)
    {
        for (int tick = 0; tick < ThroneSight.SWEEP; tick++)
        {
            if (ThroneSight.catches(tick, 0, EYE_X, EYE_Z, x, z, true, false))
                return tick;
        }
        return -1;
    }

    @Test
    void haltingHoldsTheLightStillThenCarriesTheSamePassOn()
    {
        long time = 5000;
        long offset = ThroneSight.startingAt(time, 0.4);
        assertThat(ThroneSight.progress(ThroneSight.at(time, offset, Long.MIN_VALUE))).isCloseTo(0.4, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(ThroneSight.eastward(ThroneSight.at(time, offset, Long.MIN_VALUE))).isTrue();

        // Halted now: still for HALT ticks, then on from where it stood
        long held = (long) ThroneSight.at(time, offset, Long.MIN_VALUE);
        long halted = offset - ThroneSight.HALT;
        double bearing = ThroneSight.bearing(held);
        for (int tick = 0; tick < ThroneSight.HALT; tick++)
            assertThat(ThroneSight.bearing(ThroneSight.at(time + tick, halted, held))).isEqualTo(bearing);
        assertThat(ThroneSight.at(time + ThroneSight.HALT, halted, held)).isEqualTo(held);
        assertThat(ThroneSight.at(time + ThroneSight.HALT + 1, halted, held)).isEqualTo(held + 1);
        assertThat(ThroneSight.pass(ThroneSight.at(time + ThroneSight.HALT + 1, halted, held))).isEqualTo(ThroneSight.pass(held));
    }

    @Test
    void neighbouringLightsNeverSweepInStep()
    {
        for (int dominion = 0; dominion + 1 < VoidShores.DOMINIONS; dominion++)
        {
            long apart = Math.floorMod(ThroneSight.stagger(dominion + 1) - ThroneSight.stagger(dominion), (long) ThroneSight.PERIOD);
            assertThat(Math.min(apart, ThroneSight.PERIOD - apart)).as("dominions %d and %d", dominion, dominion + 1).isGreaterThanOrEqualTo(ThroneSight.SWEEP / 4);
        }
    }
}
