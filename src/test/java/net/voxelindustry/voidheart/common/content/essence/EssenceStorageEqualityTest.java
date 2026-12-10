package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Filled storages are item components, so the hoard and stacks match them by value: a storage that went to the client and back, or through a
 * save, must still be the same kind, or the hoard can't hand it out.
 */
class EssenceStorageEqualityTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (EssenceRegistry.FIERY == null)
            EssenceRegistry.bootstrap();
    }

    @Test
    void storagesWithTheSameContentAreEqual()
    {
        var storage = new EssenceStorage(EssenceRegistry.STILLNESS, 512_000);
        storage.fill(EssenceRegistry.STILLNESS, 512_000);

        // A decoded storage is a new object with the same content
        var decoded = new EssenceStorage(EssenceRegistry.STILLNESS, 512_000);
        decoded.fill(EssenceRegistry.STILLNESS, 512_000);

        assertThat(decoded).isEqualTo(storage).hasSameHashCodeAs(storage);
        assertThat(decoded).isNotEqualTo(drained(storage));
    }

    @Test
    void matricesWithTheSameContentAreEqual()
    {
        var matrix = new MultiEssenceStorage(1_000, 4);
        matrix.fill(EssenceRegistry.FIERY, 300);
        matrix.fill(EssenceRegistry.STILLNESS, 20);

        // Decoding writes free slots back as null
        var decoded = new MultiEssenceStorage(1_000, 4);
        decoded.set(0, EssenceRegistry.FIERY, 300);
        decoded.set(1, EssenceRegistry.STILLNESS, 20);
        decoded.set(2, EssenceRegistry.EMPTY, 0);

        assertThat(decoded).isEqualTo(matrix).hasSameHashCodeAs(matrix);
        decoded.set(1, EssenceRegistry.STILLNESS, 21);
        assertThat(decoded).isNotEqualTo(matrix);
    }

    private static EssenceStorage drained(EssenceStorage storage)
    {
        var copy = storage.copy();
        copy.drain(EssenceRegistry.STILLNESS, 1);
        return copy;
    }
}
