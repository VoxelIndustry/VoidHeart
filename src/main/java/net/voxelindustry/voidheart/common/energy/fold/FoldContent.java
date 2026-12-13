package net.voxelindustry.voidheart.common.energy.fold;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * Startup registrar for the Reverse Field Fold, called once by EnergySetup since it carries void energy.
 */
public final class FoldContent
{
    public static Block                                 REVERSE_FIELD_FOLD;
    public static BlockEntityType<ReverseFieldFoldTile> REVERSE_FIELD_FOLD_TILE;

    private FoldContent()
    {
    }

    public static void register()
    {
        REVERSE_FIELD_FOLD = VoidHeartBlocks.registerBlock("reverse_field_fold", ReverseFieldFoldBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(3F, 6F)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(state -> 3)
                .sound(SoundType.GLASS), (block, properties) -> new LoreBlockItem(block, properties, "voidheart.reverse_field_fold.lore"));
        VoidHeartTiles.registerTile(REVERSE_FIELD_FOLD_TILE = FabricBlockEntityTypeBuilder.create(ReverseFieldFoldTile::new, REVERSE_FIELD_FOLD).build(),
                "reverse_field_fold");
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ReverseFieldFolds.clear());
    }
}
