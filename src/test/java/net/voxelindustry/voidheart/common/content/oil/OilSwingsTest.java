package net.voxelindustry.voidheart.common.content.oil;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OilSwingsTest
{
    private static final UUID PLAYER = new UUID(0, 1);
    private static final UUID OTHER = new UUID(0, 2);

    @Test
    void spends_onceATickWhateverTheHitsLanded()
    {
        var swings = new OilSwings();
        assertThat(swings.spends(PLAYER, 100)).isTrue();
        assertThat(swings.spends(PLAYER, 100)).isFalse();
        assertThat(swings.spends(PLAYER, 100)).isFalse();
    }

    @Test
    void spends_againOnTheNextSwing()
    {
        var swings = new OilSwings();
        swings.spends(PLAYER, 100);
        assertThat(swings.spends(PLAYER, 112)).isTrue();
    }

    @Test
    void spends_keepsEachAttackerApart()
    {
        var swings = new OilSwings();
        swings.spends(PLAYER, 100);
        assertThat(swings.spends(OTHER, 100)).isTrue();
    }

    @Test
    void spends_stillAnswersAfterPruningManyAttackers()
    {
        var swings = new OilSwings();
        for (int i = 0; i < 100; i++)
            swings.spends(new UUID(1, i), 50);
        assertThat(swings.spends(PLAYER, 60)).isTrue();
        assertThat(swings.spends(PLAYER, 60)).isFalse();
    }

    @Test
    void lingering_keepsTheLastChargeForTheRestOfItsSwingOnly()
    {
        var swings = new OilSwings();
        var sword = new Object();
        var coat = new WeaponOil(OilType.SEARING, 1);
        swings.spentLast(PLAYER, 100, sword, coat);
        assertThat(swings.lingering(PLAYER, 100, sword)).isEqualTo(coat);
        assertThat(swings.lingering(PLAYER, 112, sword)).isNull();
        assertThat(swings.lingering(PLAYER, 100, new Object())).isNull();
        assertThat(swings.lingering(OTHER, 100, sword)).isNull();
    }
}
