package net.voxelindustry.voidheart.common.content.backportal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BackPortalRulesTest
{
    @Test
    void after_givenNone_thenNothingBinds()
    {
        assertThat(BackPortalRules.Kept.after(0)).isEqualTo(new BackPortalRules.Kept(0, 0, false));
    }

    @Test
    void after_givenOne_thenItIsSpentAndBound()
    {
        var kept = BackPortalRules.Kept.after(1);
        assertThat(kept.binds()).isTrue();
        assertThat(kept.kept()).isZero();
    }

    @Test
    void after_givenSeveral_thenTheRestComeBackForTheNextDeath()
    {
        var first = BackPortalRules.Kept.after(3);
        assertThat(first.binds()).isTrue();
        assertThat(first.kept()).isEqualTo(2);

        var second = BackPortalRules.Kept.after(first.kept());
        assertThat(second.binds()).isTrue();
        assertThat(second.kept()).isEqualTo(1);
    }

    @Test
    void nearEnough_givenGroundWithinReach_thenTrue()
    {
        assertThat(BackPortalRules.nearEnough(10, -5, 10)).isTrue();
        assertThat(BackPortalRules.nearEnough(BackPortalRules.SAFE_REACH, 0, 0)).isTrue();
    }

    @Test
    void nearEnough_givenGroundFarAway_thenFalse()
    {
        assertThat(BackPortalRules.nearEnough(BackPortalRules.SAFE_REACH, 1, 0)).isFalse();
        assertThat(BackPortalRules.nearEnough(0, -200, 0)).isFalse();
    }

    @Test
    void nearEnough_givenDeathBelowTheWorld_thenOnlyTheFallAcrossCounts()
    {
        assertThat(BackPortalRules.nearEnough(3, 130, 2, true)).isTrue();
        assertThat(BackPortalRules.nearEnough(3, 130, 2, false)).isFalse();
        assertThat(BackPortalRules.nearEnough(BackPortalRules.SAFE_REACH + 1, 130, 0, true)).isFalse();
    }

    @Test
    void opening_runsFromZeroToOneOverFiveSeconds()
    {
        assertThat(BackPortalRules.OPENING_TICKS).isEqualTo(100);
        assertThat(BackPortalRules.opening(0)).isZero();
        assertThat(BackPortalRules.opening(50)).isEqualTo(0.5F);
        assertThat(BackPortalRules.opening(500)).isEqualTo(1);
    }
}
