package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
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
        // Stacks need the items' components bound, whatever ran before
        if (!Items.STICK.builtInRegistryHolder().areComponentsBound())
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup()).forEach(DataComponentInitializers.PendingComponents::apply);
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

    @Test
    void runesTakingBlocksLeaveUnripeCropsStanding()
    {
        assertThat(WorldVerbs.unripe(Blocks.WHEAT.defaultBlockState())).isTrue();
        assertThat(WorldVerbs.unripe(((net.minecraft.world.level.block.CropBlock) Blocks.WHEAT).getStateForAge(7))).isFalse();
        assertThat(WorldVerbs.unripe(Blocks.CARROTS.defaultBlockState())).isTrue();
        assertThat(WorldVerbs.unripe(((net.minecraft.world.level.block.CropBlock) Blocks.CARROTS).getStateForAge(7))).isFalse();
        assertThat(WorldVerbs.unripe(Blocks.NETHER_WART.defaultBlockState())).isTrue();
        assertThat(WorldVerbs.unripe(Blocks.SPRUCE_SAPLING.defaultBlockState())).isFalse();
        assertThat(WorldVerbs.unripe(Blocks.STONE.defaultBlockState())).isFalse();
    }
}
