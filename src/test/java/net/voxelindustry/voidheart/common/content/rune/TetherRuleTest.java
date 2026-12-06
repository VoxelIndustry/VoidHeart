package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.rune.TetherRule.State.ENDS;
import static net.voxelindustry.voidheart.common.content.rune.TetherRule.State.PULSES;
import static net.voxelindustry.voidheart.common.content.rune.TetherRule.State.WAITS;
import static org.assertj.core.api.Assertions.assertThat;

class TetherRuleTest
{
    private static final int LASTS = RuneBalance.TETHER_TICKS;

    @Test
    void aHeldTetherPulsesOnItsBeatAndWaitsBetween()
    {
        assertThat(TetherRule.at(0, LASTS, 3, 10, true, true, true)).isEqualTo(PULSES);
        assertThat(TetherRule.at(1, LASTS, 3, 10, true, true, true)).isEqualTo(WAITS);
        assertThat(TetherRule.at(RuneBalance.TETHER_PULSE_TICKS, LASTS, 3, 10, true, true, true)).isEqualTo(PULSES);
    }

    @Test
    void itBreaksOnDistanceSightDeathOrAnEmptyGiver()
    {
        assertThat(TetherRule.at(3, LASTS, 11, 10, true, true, true)).isEqualTo(ENDS);
        assertThat(TetherRule.at(3, LASTS, 3, 10, true, false, true)).isEqualTo(ENDS);
        assertThat(TetherRule.at(3, LASTS, 3, 10, false, true, true)).isEqualTo(ENDS);
        // A giver with nothing left breaks it only when a pulse comes due
        assertThat(TetherRule.at(3, LASTS, 3, 10, true, true, false)).isEqualTo(WAITS);
        assertThat(TetherRule.at(RuneBalance.TETHER_PULSE_TICKS, LASTS, 3, 10, true, true, false)).isEqualTo(ENDS);
    }

    @Test
    void itRunsItsCourseThenEnds()
    {
        assertThat(TetherRule.at(LASTS, LASTS, 3, 10, true, true, true)).isEqualTo(ENDS);
        assertThat(TetherRule.pulses(LASTS)).isEqualTo(LASTS / RuneBalance.TETHER_PULSE_TICKS);
        assertThat(TetherRule.pulses(0)).isZero();
    }
}
