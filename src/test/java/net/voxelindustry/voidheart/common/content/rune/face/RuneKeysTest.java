package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuneKeysTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aRuneWithNoKeyLetsAnythingThrough()
    {
        assertThat(RuneKeys.admits(null, Items.STICK)).isTrue();
        assertThat(RuneKeys.admits(null, Blocks.STONE.defaultBlockState())).isTrue();
        assertThat(RuneKeys.admits(null, Blocks.AIR.defaultBlockState())).isTrue();
    }

    @Test
    void aKeyedRuneLetsThroughOnlyItsKind()
    {
        var sapling = RuneKeys.of(Items.SPRUCE_SAPLING);
        assertThat(RuneKeys.admits(sapling, new ItemStack(Items.SPRUCE_SAPLING, 3))).isTrue();
        assertThat(RuneKeys.admits(sapling, Items.STICK)).isFalse();
        assertThat(RuneKeys.admits(sapling, Items.OAK_SAPLING)).isFalse();
    }

    @Test
    void aBlockIsOfTheKindItIsPlacedFrom()
    {
        var log = RuneKeys.of(Items.SPRUCE_LOG);
        assertThat(RuneKeys.admits(log, Blocks.SPRUCE_LOG.defaultBlockState())).isTrue();
        assertThat(RuneKeys.admits(log, Blocks.SPRUCE_LEAVES.defaultBlockState())).isFalse();
        assertThat(RuneKeys.admits(RuneKeys.of(Items.WHEAT_SEEDS), Blocks.WHEAT.defaultBlockState())).isTrue();
        assertThat(RuneKeys.admits(log, Blocks.AIR.defaultBlockState())).isFalse();
    }

    @Test
    void aCarryingPlaceTakesOnlyItsKeyButIsTheSamePlaceKeyedOrNot()
    {
        var place = new Carrying.Place(BlockPos.ZERO, Direction.UP, RuneKeys.of(Items.SPRUCE_SAPLING));
        assertThat(place.takes(new ItemStack(Items.SPRUCE_SAPLING))).isTrue();
        assertThat(place.takes(new ItemStack(Items.STICK))).isFalse();
        assertThat(place).isEqualTo(new Carrying.Place(BlockPos.ZERO, Direction.UP));
    }
}
