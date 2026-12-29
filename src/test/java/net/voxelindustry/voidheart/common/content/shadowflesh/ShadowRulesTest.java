package net.voxelindustry.voidheart.common.content.shadowflesh;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShadowRulesTest
{
    @Test
    void takesForm_onlyWhileAGraftedBodySprintsOnItsOwnLegs()
    {
        assertThat(ShadowRules.takesForm(true, true, false, false)).isTrue();
        assertThat(ShadowRules.takesForm(false, true, false, false)).isFalse();
        assertThat(ShadowRules.takesForm(true, false, false, false)).isFalse();
        assertThat(ShadowRules.takesForm(true, true, true, false)).isFalse();
        assertThat(ShadowRules.takesForm(true, true, false, true)).isFalse();
    }

    @Test
    void exhaustion_onlyAwayFromTheVoid()
    {
        assertThat(ShadowRules.exhaustion(false)).isPositive();
        assertThat(ShadowRules.exhaustion(true)).isZero();
    }

    @Test
    void softensFall_untilItLandsButNeverStartsWithoutACloud()
    {
        assertThat(ShadowRules.softensFall(true, false, true)).isTrue();
        assertThat(ShadowRules.softensFall(false, true, false)).isTrue();
        assertThat(ShadowRules.softensFall(false, true, true)).isFalse();
        assertThat(ShadowRules.softensFall(false, false, false)).isFalse();
    }
}
