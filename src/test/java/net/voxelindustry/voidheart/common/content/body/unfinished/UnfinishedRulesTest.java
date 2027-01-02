package net.voxelindustry.voidheart.common.content.body.unfinished;

import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class UnfinishedRulesTest
{
    @Test
    void everyOrganComesOfOnePart()
    {
        var grown = Arrays.stream(AbominationPart.values()).map(Organ::of).filter(Objects::nonNull).toList();
        assertThat(grown).containsExactlyInAnyOrder(Organ.values());
        assertThat(Organ.of(AbominationPart.WINGS)).isNull();
    }

    @Test
    void aNewOneWaitsForTheOldToWither()
    {
        var first = new Growth(0, Optional.empty());
        var second = new Growth(0, Optional.of(Organ.HORNS));
        assertThat(first.out(Growth.WITHERED)).isGreaterThan(0.3F);
        assertThat(second.out(Growth.WITHERED)).isZero();
        assertThat(Growth.withered(Growth.WITHERED)).isEqualTo(1);
        assertThat(first.out(Growth.TICKS)).isEqualTo(1);
        assertThat(second.out(Growth.TICKS)).isEqualTo(1);
        assertThat(second.over(Growth.TICKS - 1)).isFalse();
        assertThat(second.over(Growth.TICKS)).isTrue();
    }

    @Test
    void feetGoWhereTheirPlayerLooks()
    {
        assertThat(HookedFeet.pace(0, false, 0)).isEqualTo(OrganBalance.CLIMBS);
        assertThat(HookedFeet.pace(0.4, false, -30)).as("A jump carries on").isEqualTo(0.4);
        assertThat(HookedFeet.pace(-0.1, false, 60)).isNegative();
        assertThat(HookedFeet.pace(-0.1, true, 60)).as("Sneaking hangs on").isZero();
    }
}
