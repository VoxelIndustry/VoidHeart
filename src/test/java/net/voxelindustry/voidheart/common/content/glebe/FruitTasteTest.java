package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class FruitTasteTest
{
    @Test
    void onlyANourishingStrainsFruitHasATaste()
    {
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED))).isNull();
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, NOURISHING, YIELDS, FIXED))).isEqualTo(FruitTaste.STILL);
        assertThat(FruitTaste.of(Genome.pure(CARPET, SESSILE, SEEP, FRUIT, NOURISHING, YIELDS, FIXED))).isEqualTo(FruitTaste.DRAWN);
    }

    @Test
    void onlyFruitGrownOnSeepDrawsCorruptionOff()
    {
        assertThat(FruitTaste.STILL.drawsOff()).isZero();
        assertThat(FruitTaste.DRAWN.drawsOff()).isPositive();
    }

    @Test
    void onlyTheShownTemperDecides()
    {
        var crossed = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED).with(Locus.TEMPER, NOURISHING, false);
        // Whichever of the pair shows decides, never the one carried hidden
        var shown = crossed.expressed(Locus.TEMPER);
        assertThat(FruitTaste.of(crossed)).isEqualTo(shown == NOURISHING ? FruitTaste.STILL : null);
        assertThat(crossed.hidden(Locus.TEMPER)).isNotEqualTo(shown);
    }
}
