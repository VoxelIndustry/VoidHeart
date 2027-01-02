package net.voxelindustry.voidheart.common.content.conquest.haul;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HaulTest
{
    private static final int ASKS = HaulBalance.asks(WorldSize.SMALL);

    private static Haul called()
    {
        var haul = new Haul();
        haul.take(ASKS, ASKS);
        haul.call(ASKS);
        return haul;
    }

    @Test
    void takesNoMoreThanItAsks()
    {
        var haul = new Haul();

        assertThat(haul.take(ASKS - 10, ASKS)).isEqualTo(ASKS - 10);
        assertThat(haul.call(ASKS)).isFalse();
        assertThat(haul.take(100, ASKS)).isEqualTo(10);
        assertThat(haul.space(ASKS)).isZero();
        assertThat(haul.call(ASKS)).isTrue();
        assertThat(haul.call(ASKS)).as("called once").isFalse();
    }

    @Test
    void pullsOnlyOnceBegun()
    {
        var haul = called();
        haul.step();
        assertThat(haul.pulled()).isEqualTo(Haul.NOT_BEGUN);

        haul.begin();
        for (int second = 0; second < HaulBalance.SECONDS; second++)
        {
            assertThat(haul.owes()).isFalse();
            haul.step();
        }
        assertThat(haul.owes()).isTrue();
        haul.give();
        assertThat(haul.owes()).as("given once").isFalse();
        assertThat(haul.over()).isFalse();
        for (int second = 0; second < HaulBalance.AFTER_SECONDS; second++)
            haul.step();
        assertThat(haul.over()).isTrue();
    }

    @Test
    void neverBeginsUncalled()
    {
        var haul = new Haul();
        haul.take(ASKS, ASKS);
        haul.begin();
        assertThat(haul.begun()).isFalse();
    }

    @Test
    void standsStillWhileSnagged()
    {
        var haul = called();
        haul.begin();
        haul.step();
        haul.snag(true);
        haul.step();
        assertThat(haul.pulled()).isEqualTo(1);
        haul.snag(false);
        haul.step();
        assertThat(haul.pulled()).isEqualTo(2);

        haul.skipTo(HaulBalance.SECONDS);
        haul.snag(true);
        haul.step();
        assertThat(haul.pulled()).as("nothing holds what is gone").isEqualTo(HaulBalance.SECONDS + 1);
    }

    @Test
    void isKeptMidway()
    {
        var haul = called();
        haul.begin();
        haul.skipTo(70);
        var kept = Haul.CODEC.parse(JsonOps.INSTANCE, Haul.CODEC.encodeStart(JsonOps.INSTANCE, haul).getOrThrow()).getOrThrow();
        assertThat(kept.pulled()).isEqualTo(70);
        assertThat(kept.called()).isTrue();
        assertThat(kept.held()).isEqualTo(ASKS);
    }

    @Test
    void largerWorldsAskAndGiveMore()
    {
        assertThat(HaulBalance.asks(WorldSize.MIDDLING)).isBetween(HaulBalance.asks(WorldSize.SMALL) + 1, HaulBalance.asks(WorldSize.GRAND) - 1);
        assertThat(HaulBalance.gives(WorldSize.MIDDLING)).isBetween(HaulBalance.gives(WorldSize.SMALL) + 1, HaulBalance.gives(WorldSize.GRAND) - 1);
    }
}
