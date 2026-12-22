package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class GlebeStudiesTest
{
    @Test
    void whatAWeedShowsWaitsOnNothing()
    {
        var random = new SplittableRandom(5);
        for (int i = 0; i < 500; i++)
            assertThat(GlebeStudies.unstudied(WildStock.cut(random), Set.of())).isNull();
    }

    @Test
    void eachGeneWaitsOnItsResearch()
    {
        assertThat(GlebeStudies.unstudied(Genome.pure(STALK, RUNNER, LIGHT, NOTHING, INERT, YIELDS, FIXED), Set.of())).isEqualTo(GlebeStudies.CLIMBING_THINGS);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, SPORES, INERT, YIELDS, FIXED), Set.of())).isEqualTo(GlebeStudies.LAMMAS);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, ARMED, INERT, YIELDS, FIXED), List.of(GlebeStudies.LAMMAS, GlebeStudies.ROGATION)))
                .isEqualTo(GlebeStudies.THORNS_AND_THISTLES);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, THORNED, YIELDS, FIXED), Set.of())).isEqualTo(GlebeStudies.ROGATION);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, OVERGROWS, FIXED), Set.of())).isEqualTo(GlebeStudies.TARES);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, CARRION, NOTHING, INERT, YIELDS, FIXED), Set.of())).isEqualTo(GlebeStudies.HUNGRY_GROUND);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, HUNGRY, YIELDS, FIXED), List.of(GlebeStudies.ROGATION)))
                .isEqualTo(GlebeStudies.HUNGRY_GROUND);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, WILD), Set.of())).isEqualTo(GlebeStudies.SPORT);
        assertThat(GlebeStudies.unstudied(Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, DRIFTING), Set.of())).isNull();
        assertThat(GlebeStudies.unstudied(Genome.pure(ROOT, SPORE, CARRION, ESSENCE, HUNGRY, PARASITIC, FIXED), List.of(GlebeStudies.CLIMBING_THINGS,
                GlebeStudies.LAMMAS, GlebeStudies.ROGATION, GlebeStudies.TARES, GlebeStudies.HUNGRY_GROUND))).isNull();
    }
}
