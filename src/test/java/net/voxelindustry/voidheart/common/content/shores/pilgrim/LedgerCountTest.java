package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerCountTest
{
    @Test
    void everyFifthBlowOnTheSameFoeStrikesAgain()
    {
        int count = 0;
        int again = 0;
        for (int blow = 1; blow <= LedgerCount.EVERY * 3; blow++)
        {
            count = LedgerCount.next(count, blow > 1, 20);
            if (LedgerCount.strikesAgain(count))
                again++;
            assertThat(LedgerCount.strikesAgain(count)).as("blow %d", blow).isEqualTo(blow % LedgerCount.EVERY == 0);
        }
        assertThat(again).isEqualTo(3);
    }

    @Test
    void anotherFoeOrALapseStartsTheCountOver()
    {
        assertThat(LedgerCount.next(3, false, 10)).isEqualTo(1);
        assertThat(LedgerCount.next(3, true, LedgerCount.LAPSE + 1)).isEqualTo(1);
        assertThat(LedgerCount.next(3, true, LedgerCount.LAPSE)).isEqualTo(4);
        assertThat(LedgerCount.next(0, true, 0)).isEqualTo(1);
    }

    @Test
    void theBlowAfterTheFifthStartsAgainAtOne()
    {
        assertThat(LedgerCount.next(LedgerCount.EVERY, true, 10)).isEqualTo(1);
    }

    @Test
    void aSweepInTheSameTickPassesButALaterBlowOnAnotherFoeCounts()
    {
        assertThat(LedgerCount.passes(false, 0)).isTrue();
        assertThat(LedgerCount.passes(true, 0)).isFalse();
        assertThat(LedgerCount.passes(false, 1)).isFalse();
    }

    @Test
    void aClosedCountStaysOverItsFoeUntilAfterItStruckAgain()
    {
        assertThat(LedgerCount.AGAIN_AFTER).isPositive().isLessThan(LedgerCount.LAPSE);
        assertThat(LedgerCount.CLOSES).isGreaterThan(LedgerCount.AGAIN_AFTER);
    }
}
