package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.trawler.AnchorWaves;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScarWavesTest
{
    private static ReactorScar scar(float essence, ReactorEssence fuel)
    {
        return ReactorScar.left(1, 10, 64, -20, 1_000, 0.5F, essence, fuel);
    }

    @Test
    void wavesComeTwoMinutesApartFromTheFailure_threeInAll()
    {
        var scar = scar(1, ReactorEssence.SUFFERING);
        assertThat(ScarWaves.due(scar, 1_000)).isEqualTo(1);
        assertThat(ScarWaves.due(scar, 1_000 + ReactorBalance.SCAR_WAVE_INTERVAL - 1)).isEqualTo(1);
        assertThat(ScarWaves.due(scar, 1_000 + ReactorBalance.SCAR_WAVE_INTERVAL)).isEqualTo(2);
        assertThat(ScarWaves.due(scar, 1_000 + 2L * ReactorBalance.SCAR_WAVE_INTERVAL)).isEqualTo(3);
        assertThat(ScarWaves.due(scar, 1_000 + 10L * ReactorBalance.SCAR_WAVE_INTERVAL)).isZero();
    }

    @Test
    void evenTheShortestAftermathBringsEveryWave()
    {
        var scar = scar(0, ReactorEssence.SUFFERING);
        assertThat(scar.aftermathTicks()).isGreaterThan((ReactorBalance.SCAR_WAVES - 1) * ReactorBalance.SCAR_WAVE_INTERVAL);
        assertThat(ScarWaves.due(scar, 1_000 + (ReactorBalance.SCAR_WAVES - 1L) * ReactorBalance.SCAR_WAVE_INTERVAL)).isEqualTo(ReactorBalance.SCAR_WAVES);
    }

    @Test
    void noOtherFuelBringsWaves()
    {
        for (var fuel : new ReactorEssence[]{ReactorEssence.FIERY, ReactorEssence.STILLNESS, ReactorEssence.ALLICIUM, null})
            assertThat(ScarWaves.due(scar(1, fuel), 1_000)).isZero();
    }

    @Test
    void moreSufferingBringsLargerDeeperWaves()
    {
        assertThat(ScarWaves.size(scar(0, ReactorEssence.SUFFERING))).isEqualTo(ReactorBalance.SCAR_WAVE_MIN_SIZE);
        assertThat(ScarWaves.size(scar(1, ReactorEssence.SUFFERING))).isEqualTo(ReactorBalance.SCAR_WAVE_MAX_SIZE);
        assertThat(ScarWaves.depth(scar(0, ReactorEssence.SUFFERING))).isEqualTo(ReactorBalance.SCAR_WAVE_MIN_DEPTH);
        assertThat(ScarWaves.depth(scar(1, ReactorEssence.SUFFERING))).isEqualTo(ReactorBalance.SCAR_WAVE_MAX_DEPTH);
    }

    @Test
    void aWaveIsItsSizeOfTheThemesOwnMobs_withNoHeadMob()
    {
        for (int x = 0; x < 40; x++)
        {
            var scar = ReactorScar.left(1, x * 37, 64, x * 11, 5_000 + x, 0.5F, 1, ReactorEssence.SUFFERING);
            var theme = ScarWaves.theme(scar);
            assertThat(ScarWaves.theme(scar)).isEqualTo(theme);
            var wave = ScarWaves.compose(scar, RandomSource.create(x));
            assertThat(wave).hasSize(ScarWaves.size(scar));
            assertThat(wave).allSatisfy(arrival ->
            {
                assertThat(AnchorWaves.canCome(arrival.mob())).isTrue();
                assertThat(arrival.mob()).isNotEqualTo(AnchorWaves.headMob(theme));
            });
        }
    }
}
