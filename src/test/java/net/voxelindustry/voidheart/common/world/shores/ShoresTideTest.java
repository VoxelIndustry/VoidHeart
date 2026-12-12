package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresTideTest
{
    @Test
    void lowRisingHighAndFallingFillTwentyMinutes()
    {
        assertThat(ShoresTide.CYCLE).isEqualTo(20 * 60 * 20);
        assertThat(ShoresTide.phase(0)).isEqualTo(ShoresTide.Phase.LOW);
        assertThat(ShoresTide.phase(ShoresTide.LOW)).isEqualTo(ShoresTide.Phase.RISING);
        assertThat(ShoresTide.phase(ShoresTide.LOW + ShoresTide.RISE)).isEqualTo(ShoresTide.Phase.HIGH);
        assertThat(ShoresTide.phase(ShoresTide.LOW + ShoresTide.RISE + ShoresTide.HIGH)).isEqualTo(ShoresTide.Phase.FALLING);
        assertThat(ShoresTide.phase(ShoresTide.CYCLE)).isEqualTo(ShoresTide.Phase.LOW);
        assertThat(ShoresTide.HIGH).isEqualTo(3 * 60 * 20);
        assertThat(ShoresTide.RISE).isEqualTo(60 * 20);
    }

    @Test
    void theTideComesInSteadilyAndCoversTheTideZoneAtItsHeight()
    {
        assertThat(ShoresTide.line(ShoresTide.LOW - 1)).isZero();
        float last = 0;
        for (int tick = 0; tick <= ShoresTide.RISE; tick++)
        {
            float line = ShoresTide.line(ShoresTide.LOW + tick);
            assertThat(line).isGreaterThanOrEqualTo(last);
            last = line;
        }
        assertThat(ShoresTide.line(ShoresTide.LOW + ShoresTide.RISE + 1)).isEqualTo(ShoresTerrain.TIDE);
        assertThat(ShoresTide.line(ShoresTide.CYCLE - 1)).isLessThan(1);
        // A time read between ticks, as clients draw it, lies between its ticks' lines
        double between = ShoresTide.LOW + ShoresTide.RISE / 2 + 0.5;
        assertThat(ShoresTide.line(between)).isBetween(ShoresTide.line(between - 0.5), ShoresTide.line(between + 0.5));
    }

    @Test
    void theTideHoldsWhatLiesUnderItsSurfaceInsideItsLine()
    {
        long high = ShoresTide.LOW + ShoresTide.RISE + 10;
        double sand = ShoresTerrain.STRAND_TOP + 1;
        assertThat(ShoresTide.inTide(high, sand, -20)).isTrue();
        assertThat(ShoresTide.inTide(high, sand, -(ShoresTerrain.TIDE + 1))).isFalse();
        assertThat(ShoresTide.inTide(high, ShoresTide.SURFACE + 0.1, -20)).isFalse();
        // A wreck's sunk floor still fills
        assertThat(ShoresTide.inTide(high, ShoresTerrain.STRAND_TOP - 3, -20)).isTrue();
        assertThat(ShoresTide.inTide(0, sand, -20)).isFalse();
        assertThat(ShoresTide.inTide(high, sand, ShoresTide.SHORE_SLACK / 2)).isTrue();
        assertThat(ShoresTide.inTide(0, sand, ShoresTide.SHORE_SLACK / 2)).isFalse();
        // Standing on the sand, a player's eyes stay over the surface
        assertThat(sand + 1.62).isGreaterThan(ShoresTide.SURFACE);
    }

    @Test
    void theSwellSoundsForTheMinuteBeforeTheTideRises()
    {
        assertThat(ShoresTide.swelling(ShoresTide.LOW - ShoresTide.SWELL_LEAD - 1)).isFalse();
        assertThat(ShoresTide.swelling(ShoresTide.LOW - ShoresTide.SWELL_LEAD)).isTrue();
        assertThat(ShoresTide.swelling(ShoresTide.LOW - 1)).isTrue();
        assertThat(ShoresTide.swelling(ShoresTide.LOW)).isFalse();
        assertThat(ShoresTide.SWELL_LEAD).isEqualTo(60 * 20);
    }

    @Test
    void aShiftTurnsTheTideToTheStartOfAPhase()
    {
        for (long now : new long[] { 0, 777, 31_234, 9_999_999 })
        {
            for (var phase : ShoresTide.Phase.values())
            {
                long shift = ShoresTide.shiftTo(now, phase);
                assertThat(shift).isBetween(0L, (long) ShoresTide.CYCLE - 1);
                assertThat(ShoresTide.phase(now + shift)).isEqualTo(phase);
                assertThat(ShoresTide.inCycle(now + shift)).isEqualTo(ShoresTide.start(phase));
            }
        }
    }
}
