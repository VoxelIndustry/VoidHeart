package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TallymanPatternTest
{
    @Test
    void countsRunFasterAndMarksComeSoonerAsRunesBreak()
    {
        int lastCount = Integer.MAX_VALUE, lastGap = Integer.MAX_VALUE;
        for (int broken = 0; broken < PilgrimRunes.RUNES; broken++)
        {
            assertThat(TallymanPattern.countTicks(broken)).isLessThanOrEqualTo(lastCount);
            assertThat(TallymanPattern.markGap(broken)).isLessThanOrEqualTo(lastGap);
            lastCount = TallymanPattern.countTicks(broken);
            lastGap = TallymanPattern.markGap(broken);
        }
        assertThat(TallymanPattern.markGap(0)).isEqualTo(TallymanPattern.MARK_GAP);
        assertThat(TallymanPattern.markGap(PilgrimRunes.RUNES - 1)).isEqualTo(TallymanPattern.MARK_GAP_LEAST);
        assertThat(TallymanPattern.countTicks(0)).isEqualTo(TallymanPattern.STROKES * TallymanPattern.strokeTicks(0));
    }

    @Test
    void aCountLastsLongEnoughToReachAStoneAndStrikeItOff()
    {
        // The hall's stones lie at most about sixteen blocks from anywhere in its nave (ShoresCitadelTest walks it); a sprinting player covers 5.6 a second
        double farthest = 16;
        int walk = (int) Math.ceil(farthest / 5.6 * 20);
        for (int broken = 0; broken < PilgrimRunes.RUNES; broken++)
            assertThat(TallymanPattern.countTicks(broken)).as("count at %d runes", broken).isGreaterThan(walk + TallymanPattern.STRIKE_TICKS);
    }

    @Test
    void aSecondMarkHastensACountButNeverEndsIt()
    {
        assertThat(TallymanPattern.hasten(TallymanPattern.STROKES)).isEqualTo(TallymanPattern.STROKES - TallymanPattern.HASTE);
        assertThat(TallymanPattern.hasten(2)).isEqualTo(1);
        assertThat(TallymanPattern.hasten(1)).isEqualTo(1);
    }

    @Test
    void stonesRestLongerAsRunesBreak()
    {
        assertThat(TallymanPattern.stoneRest(PilgrimRunes.RUNES - 1)).isGreaterThan(TallymanPattern.stoneRest(0));
        assertThat(TallymanPattern.stoneRest(0)).isGreaterThan(TallymanPattern.MARK_GAP);
    }

    @Test
    void aPlayerStrikesAtTheNearestLitStoneWithinReach()
    {
        double[][] stands = { { 0.5, 0.5 }, { 2.5, 0.5 }, { 20.5, 0.5 } };
        boolean[] lit = { true, true, true };
        assertThat(TallymanPattern.stoneAt(1.9, 0.5, stands, lit)).isEqualTo(1);
        assertThat(TallymanPattern.stoneAt(1.0, 0.5, stands, lit)).isEqualTo(0);
        assertThat(TallymanPattern.stoneAt(10.5, 0.5, stands, lit)).isEqualTo(-1);
        lit[1] = false;
        assertThat(TallymanPattern.stoneAt(1.9, 0.5, stands, lit)).isEqualTo(0);
        lit[0] = false;
        assertThat(TallymanPattern.stoneAt(1.9, 0.5, stands, lit)).isEqualTo(-1);
    }

    @Test
    void theBlowReachesWhoeverStaysButNotWhoeverStepsAside()
    {
        assertThat(TallymanPattern.hits(0, 64, 0, 0, 64, 0)).isTrue();
        assertThat(TallymanPattern.hits(0, 64, 0, 1.2, 64, 0.8)).isTrue();
        // A jump doesn't clear it
        assertThat(TallymanPattern.hits(0, 64, 0, 0, 65.2, 0)).isTrue();
        // A step and a half aside does, and so does a raised slab's top
        assertThat(TallymanPattern.hits(0, 64, 0, 1.7, 64, 0)).isFalse();
        assertThat(TallymanPattern.hits(0, 64, 0, 0, 67, 0)).isFalse();
    }

    @Test
    void theBlowStaysRaisedThroughItsBeatThenFalls()
    {
        assertThat(TallymanPattern.fallen(0)).isZero();
        assertThat(TallymanPattern.fallen(TallymanPattern.BLOW_BEAT)).isZero();
        assertThat(TallymanPattern.fallen(TallymanPattern.BLOW_BEAT + 1)).isBetween(0.0, 1.0);
        assertThat(TallymanPattern.fallen(TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL)).isEqualTo(1);
        assertThat(TallymanPattern.fallen(TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL + 5)).isEqualTo(1);
    }
}
