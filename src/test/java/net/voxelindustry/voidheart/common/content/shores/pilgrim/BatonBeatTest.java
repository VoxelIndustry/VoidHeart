package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BatonBeatTest
{
    private static final int  PERIOD = 15;
    private static final long START  = 1000;

    @Test
    void theFirstBlowStartsTheBeatAtItsOwnTempo()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        assertThat(keep.start()).isEqualTo(START);
        assertThat(keep.period()).isEqualTo(PERIOD);
        assertThat(keep.chain()).isEqualTo(1);
        assertThat(BatonBeat.multiplier(keep.chain())).isEqualTo(1);
        assertThat(keep.nextBeat(START)).isEqualTo(START + PERIOD);
    }

    @Test
    void blowsOnEveryBeatChainUpToTheLongestAndStrikeHarder()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        for (int beat = 1; beat <= BatonBeat.LONGEST + 3; beat++)
        {
            keep = BatonBeat.strike(keep, START + (long) beat * PERIOD, PERIOD);
            assertThat(keep.chain()).as("beat %d", beat).isEqualTo(Math.min(BatonBeat.LONGEST, beat + 1));
        }
        assertThat(BatonBeat.multiplier(BatonBeat.LONGEST)).isEqualTo(1 + BatonBeat.STEP * (BatonBeat.LONGEST - 1));
        assertThat(BatonBeat.multiplier(2)).isGreaterThan(BatonBeat.multiplier(1));
    }

    @Test
    void aBlowALittleEarlyOrLateStillFallsOnTheBeat()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        assertThat(BatonBeat.strike(keep, START + PERIOD - BatonBeat.EARLY, PERIOD).chain()).isEqualTo(2);
        assertThat(BatonBeat.strike(keep, START + PERIOD + BatonBeat.LATE, PERIOD).chain()).isEqualTo(2);
        assertThat(BatonBeat.strike(keep, START + PERIOD - BatonBeat.EARLY - 1, PERIOD).chain()).isZero();
        assertThat(BatonBeat.strike(keep, START + PERIOD + BatonBeat.LATE + 1, PERIOD).chain()).isZero();
    }

    @Test
    void aBlowOffTheBeatBreaksTheChainButTheBeatKeepsGoing()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        keep = BatonBeat.strike(keep, START + PERIOD, PERIOD);
        keep = BatonBeat.strike(keep, START + PERIOD + PERIOD / 2, PERIOD);
        assertThat(keep.chain()).isZero();
        assertThat(BatonBeat.multiplier(keep.chain())).isEqualTo(1);
        assertThat(keep.start()).isEqualTo(START);
        keep = BatonBeat.strike(keep, START + 2L * PERIOD, PERIOD);
        assertThat(keep.chain()).as("the next blow on the beat starts a chain again").isEqualTo(1);
        keep = BatonBeat.strike(keep, START + 3L * PERIOD, PERIOD);
        assertThat(keep.chain()).isEqualTo(2);
    }

    @Test
    void aSecondBlowOnOneBeatBreaksTheChainButOneInTheSameTickIsTheSameBlow()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        keep = BatonBeat.strike(keep, START + PERIOD, PERIOD);
        assertThat(BatonBeat.strike(keep, START + PERIOD, PERIOD)).as("a sweep's other foes").isEqualTo(keep);
        assertThat(BatonBeat.strike(keep, START + PERIOD + 2, PERIOD).chain()).isZero();
    }

    @Test
    void aRestedBeatKeepsTheChainButTheBeatLapsesAfterLongerWithNoBlow()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        keep = BatonBeat.strike(keep, START + 2L * PERIOD, PERIOD);
        assertThat(keep.chain()).isEqualTo(2);
        assertThat(keep.runs(keep.blowAt() + (long) BatonBeat.LAPSE * PERIOD)).isTrue();
        assertThat(keep.runs(keep.blowAt() + (long) BatonBeat.LAPSE * PERIOD + 1)).isFalse();
        long late = keep.blowAt() + (long) BatonBeat.LAPSE * PERIOD + 4;
        var fresh = BatonBeat.strike(keep, late, PERIOD + 5);
        assertThat(fresh.start()).as("a lapsed beat starts over at the blow").isEqualTo(late);
        assertThat(fresh.period()).isEqualTo(PERIOD + 5);
        assertThat(fresh.chain()).isEqualTo(1);
    }

    @Test
    void theTempoLeavesRoomOverTheSwingWithinItsBounds()
    {
        assertThat(BatonBeat.period(12.5F)).as("a sword").isEqualTo(13 + BatonBeat.ROOM);
        assertThat(BatonBeat.period(20)).as("an axe").isEqualTo(20 + BatonBeat.ROOM);
        assertThat(BatonBeat.period(5)).as("a bare hand").isEqualTo(BatonBeat.QUICKEST);
        assertThat(BatonBeat.period(100)).isEqualTo(BatonBeat.SLOWEST);
        // A beat is wider than the window round it, so no blow falls on two
        assertThat(BatonBeat.QUICKEST).isGreaterThan(BatonBeat.EARLY + BatonBeat.LATE + 1);
    }

    @Test
    void theNextBeatIsAlwaysAhead()
    {
        var keep = BatonBeat.strike(null, START, PERIOD);
        for (long time = START; time < START + 4 * PERIOD; time++)
        {
            long next = keep.nextBeat(time);
            assertThat(next).isGreaterThan(time).isLessThanOrEqualTo(time + PERIOD);
            assertThat((next - START) % PERIOD).isZero();
        }
    }
}
