package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class StrainSketchTest
{
    @Test
    void theSameGenomeAlwaysDrawsTheSamePlant()
    {
        var genome = WildStock.cut(new SplittableRandom(4));
        assertThat(StrainSketch.draw(genome)).isDeepEqualTo(StrainSketch.draw(genome));
    }

    @Test
    void everyHabitDrawsSomethingAboveTheGround()
    {
        for (var habit : Allele.of(Locus.HABIT))
        {
            var pixels = StrainSketch.draw(Genome.pure(habit, FIXED));
            long drawn = Arrays.stream(pixels, 0, StrainSketch.SIZE - 2).flatMapToInt(Arrays::stream)
                    .filter(colour -> colour != 0 && colour != StrainSketch.OUTLINE && colour != StrainSketch.GROUND).count();
            assertThat(drawn).as("%s", habit).isGreaterThan(8);
        }
    }

    @Test
    void theFeedTintsThePlant()
    {
        assertThat(StrainSketch.draw(Genome.pure(STALK, LEY))).isNotEqualTo(StrainSketch.draw(Genome.pure(STALK, DARK)));
        var ley = Arrays.stream(StrainSketch.draw(Genome.pure(STALK, LEY, FIXED))).flatMapToInt(Arrays::stream).boxed().toList();
        assertThat(ley).contains(StrainSketch.bodyColours(LEY)[1], StrainSketch.bodyColours(LEY)[3]);
    }

    @Test
    void theSketchIsSeededByAlleleNamesSoItHoldsAcrossRestarts()
    {
        var genome = Genome.pure(STALK, SPORE, VOID, FRUIT, THORNED, SYMBIONT, FIXED);
        long expected = 17;
        for (var locus : Locus.values())
            expected = expected * 31 + genome.expressed(locus).name().hashCode();
        assertThat(StrainSketch.seed(genome)).isEqualTo(expected);
    }
}
