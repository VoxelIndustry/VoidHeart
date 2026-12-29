package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Which scions a stem takes, and when more of its creatures are roused for one. */
class GraftRulesTest
{
    private static final Genome FOUNDER = Genome.pure(Allele.CREEPER, Allele.SPORE, Allele.BLOOD, Allele.FRUIT, Allele.SNARING, Allele.OVERGROWS, Allele.TEEMING);

    @Test
    void itTakesWhatShowsItsFoundersHabitSpreadAndFeed()
    {
        assertThat(GraftRules.wrong(FOUNDER, FOUNDER.bent(Allele.BARREN))).isEmpty();
        assertThat(GraftRules.wrong(FOUNDER, FOUNDER.bent(Allele.BARREN).bent(Allele.THORNED).bent(Allele.SAP))).as("its temper and yield are its own").isEmpty();
        assertThat(GraftRules.wrong(FOUNDER, FOUNDER.bent(Allele.CARPET))).containsExactly(Locus.HABIT);
        assertThat(GraftRules.wrong(FOUNDER, FOUNDER.bent(Allele.CARPET).bent(Allele.RHIZOME).bent(Allele.LIGHT))).containsExactly(Locus.HABIT, Locus.SPREAD, Locus.FEED);
    }

    @Test
    void moreAreRousedAsItIsMadeAndEachMinuteUntilItHasTaken()
    {
        assertThat(IntStream.rangeClosed(0, GraftRules.TAKES + GraftRules.STAYS).filter(GraftRules::rouses)).containsExactly(0, 1200, 2400);
        int last = 0;
        for (var stage : OvergrowthStage.values())
        {
            assertThat(GraftRules.wave(stage)).as(stage.name()).isGreaterThan(last);
            last = GraftRules.wave(stage);
        }
    }

    @Test
    void itHasTakenOnceItsTimeIsUpAndNoFurther()
    {
        assertThat(GraftRules.share(0)).isZero();
        assertThat(GraftRules.share(GraftRules.TAKES / 2)).isEqualTo(0.5F);
        assertThat(GraftRules.share(GraftRules.TAKES + 400)).isEqualTo(1);
    }
}
