package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

/** What a canopy's trunk takes in and gives out. */
class TrunkLarderTest
{
    private static final Genome FRUITING = Genome.pure(CANOPY, FRUIT);
    private static final Genome SAPPY    = Genome.pure(CANOPY, SAP);

    @Test
    void itTakesOneKindUntilItIsEmptied()
    {
        var larder = TrunkLarder.EMPTY.filled(FRUITING, 10);
        assertThat(larder.held()).isEqualTo(10);
        assertThat(larder.room(SAPPY)).isZero();
        assertThat(larder.filled(SAPPY, 5)).isEqualTo(larder);
        assertThat(larder.room(FRUITING.with(Locus.FEED, WATER, true))).as("another strain bearing the same").isEqualTo(GlebeBalance.LARDER_HOLDS - 10);
        assertThat(larder.room(Genome.pure(CANOPY, FRUIT, NOURISHING))).as("fruit of another taste").isZero();
        assertThat(larder.less(10).filled(SAPPY, 5).sap()).isTrue();
    }

    @Test
    void itHoldsNoMoreThanItHasRoomFor()
    {
        var full = TrunkLarder.EMPTY.filled(FRUITING, GlebeBalance.LARDER_HOLDS + 20);
        assertThat(full.held()).isEqualTo(GlebeBalance.LARDER_HOLDS);
        assertThat(full.full()).isTrue();
        assertThat(full.swells()).isTrue();
        assertThat(TrunkLarder.EMPTY.filled(FRUITING, GlebeBalance.LARDER_HOLDS / 2 - 1).swells()).isFalse();
        assertThat(full.withBottles(99).bottles()).isEqualTo(GlebeBalance.LARDER_BOTTLES);
    }

    @Test
    void sapKeepsTheBottlesPutInForIt()
    {
        var larder = TrunkLarder.EMPTY.filled(SAPPY, 3).withBottles(2);
        assertThat(larder.sap()).isTrue();
        assertThat(larder.less(3).isEmpty()).as("its bottles are still there").isFalse();
        assertThat(larder.less(3).sap()).isFalse();
    }
}
