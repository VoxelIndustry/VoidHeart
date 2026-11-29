package net.voxelindustry.voidheart.common.content.research;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VoidGraftsTest
{
    @Test
    void hunger_untouchedBeforeTheVein()
    {
        assertThat(VoidGrafts.hungerFactor(1, false)).isEqualTo(1);
        assertThat(VoidGrafts.hungerFactor(1, true)).isEqualTo(1);
    }

    @Test
    void hunger_givenVein_thenFasterOutsideAndSlowerInside()
    {
        assertThat(VoidGrafts.hungerFactor(VoidGrafts.VEIN, false)).isGreaterThan(1);
        assertThat(VoidGrafts.hungerFactor(VoidGrafts.VEIN, true)).isLessThan(1);
        assertThat(VoidGrafts.hungerFactor(VoidGrafts.MARROW, false)).isGreaterThan(1);
    }

    @Test
    void skin_quickensOnlyInTheVoidAndNeverInTheArmor()
    {
        assertThat(VoidGrafts.skinQuickens(VoidGrafts.SECOND_HEART, true, false)).isFalse();
        assertThat(VoidGrafts.skinQuickens(VoidGrafts.SKIN, true, false)).isTrue();
        assertThat(VoidGrafts.skinQuickens(VoidGrafts.SKIN, false, false)).isFalse();
        assertThat(VoidGrafts.skinQuickens(VoidGrafts.SKIN, true, true)).isFalse();
    }

    @Test
    void skin_dragsOnlyAwayFromTheVoid()
    {
        assertThat(VoidGrafts.skinDrags(VoidGrafts.SECOND_HEART, false)).isFalse();
        assertThat(VoidGrafts.skinDrags(VoidGrafts.SKIN, false)).isTrue();
        assertThat(VoidGrafts.skinDrags(VoidGrafts.SKIN, true)).isFalse();
    }

    @Test
    void airAfter_givenDragged_thenTwiceWhatPlainLungsLose()
    {
        assertThat(VoidGrafts.airAfter(300, 299, false)).isEqualTo(299);
        assertThat(VoidGrafts.airAfter(300, 299, true)).isEqualTo(298);
        // Respiration sometimes keeps the breath, and then the Skin loses nothing either
        assertThat(VoidGrafts.airAfter(300, 300, true)).isEqualTo(300);
    }

    @Test
    void heal_givenMarrow_thenSlowerOutsideAndFasterInside()
    {
        assertThat(VoidGrafts.healFactor(VoidGrafts.VEIN, false)).isEqualTo(1);
        assertThat(VoidGrafts.healFactor(VoidGrafts.MARROW, false)).isLessThan(1);
        assertThat(VoidGrafts.healFactor(VoidGrafts.MARROW, true)).isGreaterThan(1);
    }
}
