package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MutagenTest
{
    private static final Genome LIGHT_CHILD = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, DRIFTING }, WATER, FIXED);
    private static final Genome HEAVY_CHILD = Genome.pure(CANOPY, SPORE, CARRION, ESSENCE, HUNGRY, PARASITIC, FIXED);

    @Test
    void aMutagenForcesBothGenesAtItsLocusAndNothingElse()
    {
        var forced = Mutagen.force(LIGHT_CHILD, DARK, 0.99, false);
        assertThat(forced.expressed(Locus.FEED)).isEqualTo(DARK);
        assertThat(forced.hidden(Locus.FEED)).isEqualTo(DARK);
        for (var locus : Locus.values())
        {
            if (locus == Locus.FEED)
                continue;
            assertThat(forced.expressed(locus)).isEqualTo(LIGHT_CHILD.expressed(locus));
            assertThat(forced.hidden(locus)).isEqualTo(LIGHT_CHILD.hidden(locus));
        }
    }

    @Test
    void aRecessiveAlleleStillShowsOnceForced()
    {
        // Fixed sits under Drifting, so forcing only one slot would leave it hidden
        var forced = Mutagen.force(LIGHT_CHILD, FIXED, 0.99, false);
        assertThat(forced.expressed(Locus.STEADINESS)).isEqualTo(FIXED);
    }

    @Test
    void aLightChildNeverMissesAndAHeavyOneMissesUpToTheCap()
    {
        assertThat(Mutagen.missOdds(LIGHT_CHILD)).isZero();
        assertThat(Mutagen.force(LIGHT_CHILD, DARK, 0, false).expressed(Locus.FEED)).isEqualTo(DARK);

        assertThat(HEAVY_CHILD.weight()).isGreaterThan(GlebeBalance.LIGHT_WEIGHT + 10);
        assertThat(Mutagen.missOdds(HEAVY_CHILD)).isEqualTo(GlebeBalance.MUTAGEN_MISS_MOST);
        assertThat(Mutagen.force(HEAVY_CHILD, LIGHT, 0.1, false)).isSameAs(HEAVY_CHILD);
        assertThat(Mutagen.force(HEAVY_CHILD, LIGHT, GlebeBalance.MUTAGEN_MISS_MOST, false).expressed(Locus.FEED)).isEqualTo(LIGHT);

        var middling = Genome.pure(CARPET, RUNNER, VOID, NOTHING, INERT, YIELDS, FIXED);
        int past = middling.weight() - GlebeBalance.LIGHT_WEIGHT;
        assertThat(Mutagen.missOdds(middling)).isCloseTo(past * GlebeBalance.MUTAGEN_MISS_PER_WEIGHT, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void aStrandNeverMisses()
    {
        assertThat(Mutagen.force(HEAVY_CHILD, LIGHT, 0, true).expressed(Locus.FEED)).isEqualTo(LIGHT);
    }

    @Test
    void nothingForcesWhatBreedingCantGive()
    {
        assertThatThrownBy(() -> Mutagen.force(LIGHT_CHILD, DEVOURS, 0.99, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aStrandsChoiceStepsThroughTheBredAllelesOfALocusAndWraps()
    {
        assertThat(Mutagen.nextChoice(Locus.RIVALRY, null)).isEqualTo(YIELDS);
        // A choice left from another locus starts that locus over
        assertThat(Mutagen.nextChoice(Locus.RIVALRY, DARK)).isEqualTo(YIELDS);
        var seen = new java.util.ArrayList<Allele>();
        var choice = Mutagen.nextChoice(Locus.RIVALRY, null);
        for (int i = 0; i < Allele.bred(Locus.RIVALRY).size(); i++)
        {
            seen.add(choice);
            choice = Mutagen.nextChoice(Locus.RIVALRY, choice);
        }
        assertThat(seen).containsExactlyElementsOf(Allele.bred(Locus.RIVALRY)).doesNotContain(DEVOURS);
        assertThat(choice).isEqualTo(YIELDS);
    }
}
