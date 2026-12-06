package net.voxelindustry.voidheart.common.content.rune.complex;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LaidComplexesTest
{
    @Test
    void aChunkReadBackInTheRunThatTookTheComplexProvesNothing()
    {
        var migration = new LaidComplexes.Migration();
        migration.moved(7);

        assertThat(migration.proven(7)).isFalse();
        assertThat(migration.proven(8)).isTrue();
    }

    @Test
    void aChunkReadBackInALaterRunProvesTheComplexOnDisk()
    {
        var first = new LaidComplexes.Migration();
        first.moved(7);

        var restarted = new LaidComplexes.Migration();

        assertThat(restarted.proven(7)).isTrue();
    }

    @Test
    void anErasedComplexIsForgotten()
    {
        var migration = new LaidComplexes.Migration();
        migration.moved(7);
        migration.erased(7);

        assertThat(migration.proven(7)).isTrue();
    }
}
