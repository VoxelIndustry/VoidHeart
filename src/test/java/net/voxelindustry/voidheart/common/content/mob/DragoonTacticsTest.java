package net.voxelindustry.voidheart.common.content.mob;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DragoonTacticsTest
{
    private static final long NEVER = Long.MIN_VALUE;

    @Test
    void aloneItKicksAsItAlwaysDid()
    {
        for (int streak = 0; streak < 20; streak++)
            assertThat(DragoonTactics.winds(streak, 1)).isFalse();
        assertThat(DragoonTactics.vents(1, 3, true, true)).isFalse();
        assertThat(DragoonTactics.tiresOfQuarry(100_000, 1, 0)).isFalse();
    }

    @Test
    void aPartyWindsItAfterAFewKicksInARow()
    {
        for (int streak = 1; streak < DragoonTactics.KICK_STREAK; streak++)
            assertThat(DragoonTactics.winds(streak, 4)).isFalse();
        assertThat(DragoonTactics.winds(DragoonTactics.KICK_STREAK, 4)).isTrue();
    }

    @Test
    void itVentsOnlyWhileWindedAndCrowded()
    {
        assertThat(DragoonTactics.vents(4, 4, false, true)).isFalse();
        assertThat(DragoonTactics.vents(4, DragoonTactics.VENT_CROWD, true, false)).isTrue();
        assertThat(DragoonTactics.vents(4, 1, true, false)).isFalse();
        // One player hugging it too close for its beam is thrown off too
        assertThat(DragoonTactics.vents(2, 1, true, true)).isTrue();
        assertThat(DragoonTactics.vents(2, 0, true, true)).isFalse();
    }

    @Test
    void itTiresOfOneQuarryOnlyWithAnotherToTurnTo()
    {
        assertThat(DragoonTactics.tiresOfQuarry(DragoonTactics.QUARRY_HOLD_TICKS - 1, 4, 3)).isFalse();
        assertThat(DragoonTactics.tiresOfQuarry(DragoonTactics.QUARRY_HOLD_TICKS, 4, 3)).isTrue();
        assertThat(DragoonTactics.tiresOfQuarry(DragoonTactics.QUARRY_HOLD_TICKS, 4, 0)).isFalse();
    }

    @Test
    void itTurnsToWhoeverItChasedLeastLately()
    {
        assertThat(DragoonTactics.nextQuarry(new long[] { 500, NEVER, 200 }, new double[] { 3, 20, 5 })).isEqualTo(1);
        assertThat(DragoonTactics.nextQuarry(new long[] { 500, 300, 200 }, new double[] { 3, 20, 5 })).isEqualTo(2);
        // Among those never chased, the nearest
        assertThat(DragoonTactics.nextQuarry(new long[] { NEVER, NEVER }, new double[] { 9, 4 })).isEqualTo(1);
        assertThat(DragoonTactics.nextQuarry(new long[0], new double[0])).isEqualTo(-1);
    }

    @Test
    void itsBeamOpensOnSomeoneStandingOffWhenItsTargetHugsIt()
    {
        assertThat(DragoonTactics.beamMark(true, new long[] { NEVER }, new double[] { 10 })).isEqualTo(-1);
        assertThat(DragoonTactics.beamMark(false, new long[0], new double[0])).isEqualTo(-2);
        assertThat(DragoonTactics.beamMark(false, new long[] { 400, NEVER, NEVER }, new double[] { 20, 8, 14 })).isEqualTo(2);
        assertThat(DragoonTactics.beamMark(false, new long[] { 400, 100 }, new double[] { 20, 8 })).isEqualTo(1);
    }
}
