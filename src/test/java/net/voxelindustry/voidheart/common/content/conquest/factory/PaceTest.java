package net.voxelindustry.voidheart.common.content.conquest.factory;

import org.junit.jupiter.api.Test;

import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class PaceTest
{
    private static final int FOUR_SECONDS = 4 * ScoreDrumTile.BEAT;

    private static long strikes(long from, boolean quick)
    {
        return LongStream.range(from, from + FOUR_SECONDS).filter(tick -> Pace.strikes(tick, quick)).count();
    }

    @Test
    void daylightHasADrumStrikeHalfAsOftenAgain()
    {
        for (long from : new long[] { 0, 7, 13, 9_000_000_001L })
        {
            assertThat(strikes(from, false)).isEqualTo(4);
            assertThat(strikes(from, true)).isEqualTo(6);
        }
    }

    @Test
    void aBeatIsDrawnWholeBeforeTheNextIsStruck()
    {
        long last = -1;
        for (long tick = 0; tick < FOUR_SECONDS; tick++)
            if (Pace.strikes(tick, true))
            {
                if (last >= 0)
                    assertThat(Pace.into(tick - last, true)).isBetween(ScoreDrumTile.BEAT - 1.01, ScoreDrumTile.BEAT + 1.01);
                last = tick;
            }
        assertThat(Pace.into(5, false)).isEqualTo(5);
    }

    @Test
    void whatABodyCostsInVoidEnergyStaysTheSame()
    {
        for (int aTick : new int[] { 1, 7, 40 })
        {
            double beat = ScoreDrumTile.BEAT * 2 / 3D;
            assertThat(Pace.draws(aTick, true) * beat).isBetween((double) aTick * ScoreDrumTile.BEAT, (aTick + 1D) * ScoreDrumTile.BEAT);
            assertThat(Pace.draws(aTick, false)).isEqualTo(aTick);
        }
    }
}
