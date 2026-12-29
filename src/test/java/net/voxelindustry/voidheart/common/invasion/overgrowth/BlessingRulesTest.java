package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BlessingRulesTest
{
    @Test
    void aTwinStrikesHalfAsHardAsItsKindWithinBounds()
    {
        assertThat(BlessingRules.blow(0)).as("a kind that never strikes").isEqualTo(3);
        assertThat(BlessingRules.blow(4)).isEqualTo(3);
        assertThat(BlessingRules.blow(10)).isEqualTo(5);
        assertThat(BlessingRules.blow(60)).as("the hardest hitter").isEqualTo(8);
    }

    @Test
    void whatIsSlowToAngerIsLeftBeUntilItHunts()
    {
        assertThat(BlessingRules.foe(false, false, true, false)).as("a monster").isTrue();
        assertThat(BlessingRules.foe(false, false, true, true)).as("a monster that leaves whoever leaves it").isFalse();
        assertThat(BlessingRules.foe(false, true, true, true)).as("once it hunts them").isTrue();
        assertThat(BlessingRules.foe(true, false, false, false)).as("whoever they fight").isTrue();
        assertThat(BlessingRules.foe(false, false, false, false)).as("a cow in a field").isFalse();
    }

    @Test
    void itsEggsAreDownBeforeTheTwoGetUp()
    {
        assertThat(NuncioRules.GETS_UP).as("a dying creature is drawn for 20 ticks").isLessThan(20);
        assertThat(BlessingRules.LASTS).isGreaterThan(BlessingRules.BLESSED);
    }
}
