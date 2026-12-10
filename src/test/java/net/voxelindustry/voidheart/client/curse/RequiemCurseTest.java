package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequiemCurseTest
{
    @Test
    void drainsAHeartAStepToNothing()
    {
        assertThat(RequiemCurse.shownHealth(0, 20, 20)).isEqualTo(20);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.HEART_EVERY - 1, 20, 20)).isEqualTo(20);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.HEART_EVERY, 20, 20)).isEqualTo(18);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.HEART_EVERY * 10, 20, 20)).isEqualTo(0);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.REFILL_AT - 1, 20, 20)).isEqualTo(0);
    }

    @Test
    void neverShowsMoreThanThePlayerHolds()
    {
        assertThat(RequiemCurse.shownHealth(RequiemCurse.HEART_EVERY, 20, 7)).isEqualTo(7);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.REFILL_AT + 40, 20, 13)).isEqualTo(13);
    }

    @Test
    void refillsAHalfHeartATickFromTheLeft()
    {
        assertThat(RequiemCurse.shownHealth(RequiemCurse.REFILL_AT, 20, 20)).isEqualTo(0);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.REFILL_AT + 5, 20, 20)).isEqualTo(5);
        assertThat(RequiemCurse.shownHealth(RequiemCurse.REFILL_AT + 20, 20, 20)).isEqualTo(20);
    }

    @Test
    void refillsBeforeTheServerLetsGo()
    {
        assertThat(RequiemCurse.REFILL_AT + 20).isLessThanOrEqualTo(net.voxelindustry.voidheart.common.curse.CurseTimings.REQUIEM_TICKS);
    }
}
