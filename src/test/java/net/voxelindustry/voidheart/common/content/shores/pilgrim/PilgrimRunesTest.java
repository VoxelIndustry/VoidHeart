package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PilgrimRunesTest
{
    private static final float[] HEALTHS = { 660, 990, 1320, 371.5F };

    @Test
    void oneRuneBreaksAtEachEleventhOfItsHealth()
    {
        for (float max : HEALTHS)
        {
            assertThat(PilgrimRunes.broken(max, max)).isZero();
            for (int rune = 1; rune <= PilgrimRunes.RUNES; rune++)
            {
                float threshold = PilgrimRunes.healthAt(rune, max);
                assertThat(PilgrimRunes.broken(threshold, max)).as("max %s at rune %d's threshold", max, rune).isEqualTo(rune);
                if (rune < PilgrimRunes.RUNES)
                    assertThat(PilgrimRunes.broken(threshold + max / 1000, max)).as("max %s just over rune %d's threshold", max, rune).isEqualTo(rune - 1);
            }
            assertThat(PilgrimRunes.broken(0, max)).isEqualTo(PilgrimRunes.RUNES);
            assertThat(PilgrimRunes.broken(-5, max)).isEqualTo(PilgrimRunes.RUNES);
        }
    }

    @Test
    void healthGrownByAPartyKeepsTheRunesItBroke()
    {
        // A mate joining grows its health by a share, keeping the share it had left, so its runes don't mend
        float max = 660;
        for (int rune = 0; rune <= PilgrimRunes.RUNES; rune++)
        {
            float share = PilgrimRunes.healthAt(rune, max) / max;
            assertThat(PilgrimRunes.broken(share * max * 1.5F, max * 1.5F)).isEqualTo(rune);
        }
    }

    @Test
    void itsMusterRisesEveryFewRunesButNotAtItsFall()
    {
        int waves = 0;
        for (int rune = 1; rune <= PilgrimRunes.RUNES; rune++)
        {
            if (PilgrimRunes.callsWave(rune))
                waves++;
        }
        assertThat(waves).isEqualTo(3);
        assertThat(PilgrimRunes.callsWave(PilgrimRunes.RUNES)).isFalse();
        assertThat(PilgrimRunes.callsWave(0)).isFalse();
        assertThat(PilgrimRunes.wavesBetween(0, PilgrimRunes.RUNES)).isEqualTo(3);
        // A blow that breaks several runes at once still calls every wave it passes
        assertThat(PilgrimRunes.wavesBetween(2, 7)).isEqualTo(2);
        assertThat(PilgrimRunes.wavesBetween(3, 5)).isZero();
    }

    @Test
    void eachBreakMakesItBleedMoreAndRestLess()
    {
        for (int rune = 1; rune < PilgrimRunes.RUNES; rune++)
        {
            assertThat(PilgrimRunes.rest(rune)).isLessThanOrEqualTo(PilgrimRunes.rest(rune - 1));
            assertThat(PilgrimRunes.poolEvery(rune)).isLessThanOrEqualTo(PilgrimRunes.poolEvery(rune - 1));
            assertThat(PilgrimRunes.bleed(rune)).isGreaterThan(PilgrimRunes.bleed(rune - 1));
        }
        assertThat(PilgrimRunes.rest(0)).isEqualTo(PilgrimRunes.REST_WHOLE);
        assertThat(PilgrimRunes.rest(PilgrimRunes.RUNES - 1)).isEqualTo(PilgrimRunes.REST_BROKEN);
        assertThat(PilgrimRunes.poolEvery(PilgrimRunes.RUNES - 1)).isEqualTo(PilgrimRunes.POOL_BROKEN);
    }

    @Test
    void itsPatternGrowsInSteps()
    {
        assertThat(PilgrimRunes.step(0)).isZero();
        assertThat(PilgrimRunes.step(PilgrimRunes.STEP_EVERY - 1)).isZero();
        assertThat(PilgrimRunes.step(PilgrimRunes.STEP_EVERY)).isEqualTo(1);
        assertThat(PilgrimRunes.step(PilgrimRunes.RUNES)).isEqualTo(PilgrimRunes.STEPS - 1);
        for (int rune = 1; rune <= PilgrimRunes.RUNES; rune++)
            assertThat(PilgrimRunes.step(rune)).isGreaterThanOrEqualTo(PilgrimRunes.step(rune - 1));
    }

    @Test
    void theHallsWaveThinsWithEachBrokenKilnAndNeverOutnumbersTheCaptives()
    {
        assertThat(PilgrimRunes.hallWave(3, 100)).isEqualTo(6);
        assertThat(PilgrimRunes.hallWave(2, 100)).isEqualTo(4);
        assertThat(PilgrimRunes.hallWave(1, 100)).isEqualTo(2);
        assertThat(PilgrimRunes.hallWave(0, 100)).isZero();
        assertThat(PilgrimRunes.hallWave(3, 3)).isEqualTo(3);
        assertThat(PilgrimRunes.hallWave(3, 0)).isZero();
    }
}
