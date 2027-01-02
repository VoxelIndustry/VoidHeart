package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GateStoreTest
{
    private static final int OPEN = 16, POUR = GateBalance.pour(OPEN);

    @Test
    void aFullStoreFeedsItsWorldForHalfAnHour()
    {
        var store = GateStore.of(OPEN);
        assertThat(store.take(true, Integer.MAX_VALUE)).isEqualTo(store.room());
        store.take(false, Integer.MAX_VALUE);

        int seconds = 0;
        for (; store.pours(POUR) >= POUR; seconds++)
            store.pay(store.pours(POUR));

        assertThat(seconds).isEqualTo(GateBalance.STORES_SECONDS);
        assertThat(POUR).isEqualTo(640);
    }

    @Test
    void oneEssenceAloneFeedsNothing()
    {
        var store = GateStore.of(OPEN);
        store.take(true, 5000);
        assertThat(store.pours(POUR)).isZero();
        assertThat(store.starves(true, POUR)).isFalse();
        assertThat(store.starves(false, POUR)).isTrue();

        store.take(false, 100);
        assertThat(store.pours(POUR)).isEqualTo(200);
        store.pay(200);
        assertThat(store.held(true)).isEqualTo(4900);
        assertThat(store.held(false)).isZero();
    }

    @Test
    void itTakesNoMoreThanItHasRoomForAndIsSaved()
    {
        var store = GateStore.of(1);
        assertThat(store.take(false, store.room() + 50)).isEqualTo(store.room());
        assertThat(store.take(false, 1)).isZero();
        store.pay(0.5);
        assertThat(store.space(false)).isZero();

        var read = GateStore.CODEC.parse(JsonOps.INSTANCE, GateStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()).getOrThrow();
        assertThat(read.held(false)).isEqualTo(store.held(false));
        assertThat(read.room()).isEqualTo(store.room());
    }

    @Test
    void whatItHoldsOutlastsItsRoom()
    {
        var store = GateStore.of(4);
        store.take(true, Integer.MAX_VALUE);
        int full = store.held(true);

        store.fit(2);
        assertThat(store.room()).isEqualTo(full / 2);
        assertThat(store.held(true)).isEqualTo(full);
        assertThat(store.take(true, 10)).isZero();

        store.fit(8);
        assertThat(store.space(true)).isEqualTo(full);
    }
}
