package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SenseRulesTest
{
    @Test
    void senses_givenEyes_thenOnlyWhatIsInSightWithinReach()
    {
        assertThat(SenseRules.senses(10, 24, true, 0, true)).isTrue();
        assertThat(SenseRules.senses(10, 24, false, 0, true)).isFalse();
        assertThat(SenseRules.senses(30, 24, true, 0, false)).isFalse();
    }

    @Test
    void senses_givenEars_thenOnlyWhatIsNoisyWallsOrNot()
    {
        assertThat(SenseRules.senses(12, 0, false, 16, true)).isTrue();
        assertThat(SenseRules.senses(12, 0, false, 16, false)).isFalse();
        assertThat(SenseRules.senses(20, 0, true, 16, true)).isFalse();
    }

    @Test
    void senses_givenNoSenses_thenNothing()
    {
        assertThat(SenseRules.senses(1, 0, true, 0, true)).isFalse();
    }

    @Test
    void noisy_givenSprintingFastOrFighting_thenHeard()
    {
        assertThat(SenseRules.noisy(true, 0, SenseRules.NO_FIGHT)).isTrue();
        assertThat(SenseRules.noisy(false, AbominationBalance.HEARD_SPEED + 0.01, SenseRules.NO_FIGHT)).isTrue();
        assertThat(SenseRules.noisy(false, 0, 0)).isTrue();
        assertThat(SenseRules.noisy(false, 0, AbominationBalance.HEARD_FIGHT_TICKS)).isTrue();
    }

    @Test
    void noisy_givenStillAndLongPastAFight_thenUnheard()
    {
        assertThat(SenseRules.noisy(false, AbominationBalance.HEARD_SPEED, SenseRules.NO_FIGHT)).isFalse();
        assertThat(SenseRules.noisy(false, 0, AbominationBalance.HEARD_FIGHT_TICKS + 1)).isFalse();
    }
}
