package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class ChangelingRulesTest
{
    @Test
    void itKneelsUnderAQuarterOfItsHealthAndStaysThereWhenSpared()
    {
        assertThat(ChangelingRules.kneels(7.5F, 30)).isFalse();
        assertThat(ChangelingRules.kneels(7.4F, 30)).isTrue();
        assertThat(ChangelingRules.kneels(30 * ChangelingRules.SPARED_AT, 30)).isTrue();
        assertThat(ChangelingRules.kneels(30 * ChangelingRules.RISES_AT, 30)).isFalse();
    }

    @Test
    void everyTemperStrikesAndTheMostAgainstTheNearlyDeadIsHungry()
    {
        for (var temper : Allele.of(Locus.TEMPER))
            assertThat(ChangelingRules.blow(temper, 20, 20)).as(temper + " strikes").isPositive();
        assertThat(ChangelingRules.blow(HUNGRY, 4, 20)).isGreaterThan(ChangelingRules.blow(HUNGRY, 5, 20));
        assertThat(ChangelingRules.blow(INERT, 4, 20)).isEqualTo(ChangelingRules.blow(INERT, 20, 20));
        assertThat(ChangelingRules.feeds(HUNGRY, 6)).isPositive();
        assertThat(ChangelingRules.feeds(THORNED, 6)).isZero();
    }

    @Test
    void onlyThornedChargesAndNeverFromWithinReach()
    {
        for (var temper : Allele.of(Locus.TEMPER))
            assertThat(ChangelingRules.charges(temper, 7)).as(temper + " charges").isEqualTo(temper == THORNED);
        assertThat(ChangelingRules.charges(THORNED, ChangelingRules.REACH)).isFalse();
        assertThat(ChangelingRules.charges(THORNED, 15)).isFalse();
        // A charge begun at its furthest nearly reaches where its foe stood
        assertThat(ChangelingRules.CHARGE_TICKS * ChangelingRules.CHARGE_SPEED).isBetween(ChangelingRules.CHARGES_FROM, ChangelingRules.CHARGES_TO);
    }

    @Test
    void onlyThreeTempersLetThemselvesOutRoundIt()
    {
        for (var temper : Allele.of(Locus.TEMPER))
            assertThat(ChangelingRules.shedsEvery(temper) > 0).as(temper + " sheds").isEqualTo(temper == SNARING || temper == SOPORIFIC || temper == NOURISHING);
    }
}
