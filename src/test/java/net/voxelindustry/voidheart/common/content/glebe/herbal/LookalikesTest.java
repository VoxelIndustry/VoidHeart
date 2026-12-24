package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Strains reading the same in the Herbal are told apart, and those that don't are left alone. */
class LookalikesTest
{
    private static final Genome PLAIN      = strain(GLOW, DRIFTING);
    private static final Genome HIDES_LEY  = strain(GLOW, DRIFTING, LEY);
    private static final Genome HIDES_SEEP = strain(GLOW, DRIFTING, SEEP);
    private static final Genome STEADY     = strain(GLOW, FIXED);
    private static final Genome BARREN     = strain(NOTHING, DRIFTING);

    @Test
    void strainsShowingTheSameGenesAreNumberedAsTheyWereGrown()
    {
        var told = Lookalikes.of(List.of(PLAIN, BARREN, HIDES_LEY, STEADY, HIDES_SEEP));
        assertThat(List.of(PLAIN, HIDES_LEY, HIDES_SEEP)).extracting(told::place).containsExactly(1, 2, 3);
        assertThat(List.of(BARREN, STEADY)).extracting(told::place).containsExactly(1, 1);
    }

    @Test
    void aLaterStrainChangesNoNumber()
    {
        assertThat(Lookalikes.of(List.of(PLAIN, HIDES_LEY)).place(HIDES_LEY)).isEqualTo(Lookalikes.of(List.of(PLAIN, HIDES_LEY, HIDES_SEEP)).place(HIDES_LEY));
    }

    @Test
    void steadinessIsToldOnlyWhereItAloneDiffers()
    {
        var told = Lookalikes.of(List.of(PLAIN, STEADY, BARREN));
        assertThat(told.bySteadiness(PLAIN)).isTrue();
        assertThat(told.bySteadiness(STEADY)).isTrue();
        assertThat(told.bySteadiness(BARREN)).isFalse();
    }

    @Test
    void aStrainNeverGrownIsNoLookalike()
    {
        assertThat(Lookalikes.NONE.place(PLAIN)).isEqualTo(1);
        assertThat(Lookalikes.NONE.bySteadiness(PLAIN)).isFalse();
    }

    private static Genome strain(Allele yield, Allele steadiness, Allele... hidden)
    {
        return Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, yield, INERT, YIELDS, steadiness }, hidden);
    }
}
