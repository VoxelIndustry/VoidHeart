package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Barren comes of Fallow Salt alone, which never misses, and grows as the one plant it was set as. */
class BarrenTest
{
    private static final Genome LIGHT_STRAIN = Genome.pure(CARPET, RUNNER, LIGHT, FRUIT, INERT, YIELDS, DRIFTING);
    private static final Genome HEAVY        = Genome.pure(CANOPY, SPORE, CARRION, ESSENCE, HUNGRY, PARASITIC, TEEMING);

    private static long at(int x, int z)
    {
        return GlebeField.at(x, z);
    }

    @Test
    void theSaltMakesTheHeaviestChildBarrenAndNothingElseOfIt()
    {
        var forced = Mutagen.force(HEAVY.bent(WILD), BARREN, 0, true);
        assertThat(forced.barren()).isTrue();
        assertThat(forced.hidden(Locus.STEADINESS)).isEqualTo(BARREN);
        for (var locus : Locus.values())
            if (locus != Locus.STEADINESS)
                assertThat(forced.expressed(locus)).isEqualTo(HEAVY.expressed(locus));
        assertThatThrownBy(() -> Mutagen.force(HEAVY, TEEMING, 0.99, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nothingBreedsIt()
    {
        assertThat(BARREN.bred).isFalse();
        assertThat(Allele.bred(Locus.STEADINESS)).doesNotContain(BARREN);
        var random = new SplittableRandom(3);
        var strain = LIGHT_STRAIN;
        for (int i = 0; i < 2000; i++)
        {
            strain = strain.sport(random);
            assertThat(strain.barren()).isFalse();
            assertThat(strain.hidden(Locus.STEADINESS)).isNotEqualTo(BARREN);
        }
    }

    @Test
    void itStaysTheOnePlantItWasSetAs()
    {
        var glebe = new Glebe();
        var ground = new GlebeField(33, 33);
        var barren = glebe.plant(LIGHT_STRAIN.bent(BARREN), at(8, 8));
        var other = glebe.plant(LIGHT_STRAIN, at(24, 24));
        var random = new SplittableRandom(5);
        for (int step = 0; step < 600; step++)
            for (int id : new int[] { barren.id(), other.id() })
                glebe.step(id, ground, random);
        assertThat(glebe.planting(barren.id()).cells()).containsExactly(at(8, 8));
        assertThat(glebe.cell(at(8, 8)).stage()).as("it ripens as any other").isEqualTo(Glebe.Stage.RIPE);
        assertThat(glebe.planting(other.id()).cells()).hasSizeGreaterThan(20);
    }
}
