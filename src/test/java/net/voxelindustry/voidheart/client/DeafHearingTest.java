package net.voxelindustry.voidheart.client;

import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DeafHearingTest
{
    @Test
    void creaturesGoSilentAndTheWorldFaint()
    {
        assertThat(DeafHearing.volume(SoundSource.HOSTILE, 80)).isZero();
        assertThat(DeafHearing.volume(SoundSource.NEUTRAL, 80)).isZero();
        assertThat(DeafHearing.volume(SoundSource.BLOCKS, 80)).isEqualTo(DeafHearing.WORLD_THROUGH);
        assertThat(DeafHearing.volume(SoundSource.PLAYERS, 80)).isEqualTo(DeafHearing.WORLD_THROUGH);
        assertThat(DeafHearing.volume(SoundSource.WEATHER, 80)).isEqualTo(DeafHearing.WORLD_THROUGH);
    }

    @Test
    void musicTheInterfaceAndTheMasterAreUntouched()
    {
        for (var source : new SoundSource[] { SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.UI, SoundSource.MASTER })
            assertThat(DeafHearing.volume(source, 80)).isEqualTo(1);
    }

    @Test
    void hearingComesBackOverTheLastSecond()
    {
        assertThat(DeafHearing.volume(SoundSource.HOSTILE, DeafHearing.RETURN_TICKS)).isZero();
        assertThat(DeafHearing.volume(SoundSource.HOSTILE, DeafHearing.RETURN_TICKS / 2)).isCloseTo(0.5F, within(1e-4F));
        assertThat(DeafHearing.volume(SoundSource.BLOCKS, DeafHearing.RETURN_TICKS / 2)).isCloseTo(0.6F, within(1e-4F));
        assertThat(DeafHearing.volume(SoundSource.HOSTILE, 1)).isGreaterThan(0.9F);
        assertThat(DeafHearing.volume(SoundSource.HOSTILE, 0)).isEqualTo(1);
    }

    @Test
    void creaturesAreUnsubtitledUntilHearingIsHalfBack()
    {
        assertThat(DeafHearing.subtitled(SoundSource.HOSTILE, 80)).isFalse();
        assertThat(DeafHearing.subtitled(SoundSource.NEUTRAL, 80)).isFalse();
        assertThat(DeafHearing.subtitled(SoundSource.BLOCKS, 80)).isTrue();
        assertThat(DeafHearing.subtitled(SoundSource.HOSTILE, DeafHearing.RETURN_TICKS / 2)).isTrue();
        assertThat(DeafHearing.subtitled(SoundSource.HOSTILE, 0)).isTrue();
    }
}
