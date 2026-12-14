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
}
