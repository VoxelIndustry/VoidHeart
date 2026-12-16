package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A grafted creature's sowings join one planting and share its lineage's reach, so they stop once it is filled. */
class GlebeSowTest
{
    @Test
    void sowingJoinsThePlantingUntilItsReachIsFilled()
    {
        var glebe = new Glebe();
        var strain = Genome.pure(Allele.CANOPY, Allele.SPORE, Allele.CARRION, Allele.ESSENCE, Allele.HUNGRY, Allele.PARASITIC, Allele.FIXED);
        var planting = glebe.plant(strain, BlockPos.asLong(0, 64, 0), 3);
        assertThat(glebe.sow(planting.id(), BlockPos.asLong(0, 64, 0))).as("a taken place").isNull();
        assertThat(glebe.sow(planting.id(), BlockPos.asLong(5, 64, 0))).isSameAs(planting);
        assertThat(glebe.sow(planting.id(), BlockPos.asLong(9, 64, 3))).isSameAs(planting);
        assertThat(glebe.sow(planting.id(), BlockPos.asLong(12, 64, 3))).as("past the reach").isNull();
        assertThat(glebe.lineage(planting.lineage()).count()).isEqualTo(3);
        assertThat(glebe.sow(planting.id() + 1, BlockPos.asLong(20, 64, 3))).as("a planting that never stood").isNull();
    }
}
