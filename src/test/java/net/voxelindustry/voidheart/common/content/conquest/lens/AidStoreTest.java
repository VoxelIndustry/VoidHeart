package net.voxelindustry.voidheart.common.content.conquest.lens;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AidStoreTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        EssenceRegistry.bootstrap();
    }

    @Test
    void pour_givenMoreThanTwoCasts_thenOnlyTwoAreKept()
    {
        var store = new AidStore();

        assertThat(store.pour(EssenceRegistry.CONTRAVOID, 15_000)).isEqualTo(15_000);
        assertThat(store.pour(EssenceRegistry.CONTRAVOID, 15_000)).isEqualTo(5_000);
        assertThat(store.room(EssenceRegistry.CONTRAVOID)).isZero();
        assertThat(store.room(EssenceRegistry.FIERY)).isEqualTo(200_000);
    }

    @Test
    void pour_givenAnEssenceNoRiteTakes_thenNone()
    {
        assertThat(new AidStore().pour(EssenceRegistry.EMPTY, 500)).isZero();
    }

    @Test
    void spend_givenLessThanACast_thenNothingGoes()
    {
        var store = new AidStore();
        store.pour(EssenceRegistry.VOID, 100_000);

        assertThat(store.spend(Aid.VOID)).isTrue();
        assertThat(store.amount(Aid.VOID)).isZero();
        store.pour(EssenceRegistry.VOID, 99_999);
        assertThat(store.spend(Aid.VOID)).isFalse();
        assertThat(store.amount(Aid.VOID)).isEqualTo(99_999);
    }

    @Test
    void whatIsKeptIsReadBack()
    {
        var store = new AidStore();
        store.pour(EssenceRegistry.STILLNESS, 1234);
        store.pour(EssenceRegistry.OFFERING, 100_000);

        var read = AidStore.CODEC.parse(NbtOps.INSTANCE, AidStore.CODEC.encodeStart(NbtOps.INSTANCE, store).getOrThrow()).getOrThrow();

        assertThat(read.amounts()).isEqualTo(store.amounts());
    }
}
