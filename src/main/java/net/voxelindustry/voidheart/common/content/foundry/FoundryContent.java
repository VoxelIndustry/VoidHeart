package net.voxelindustry.voidheart.common.content.foundry;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The Foundry's machines, still running in the void: drop presses beating on their dies, and belts carrying whatever stands on them.
 */
public final class FoundryContent
{
    public static Block DROP_PRESS;
    public static Block PRESS_DIE;
    public static Block CONVEYOR;

    public static BlockEntityType<DropPressTile> DROP_PRESS_TILE;

    private FoundryContent()
    {
    }

    public static void register()
    {
        FoundrySounds.register();

        DROP_PRESS = VoidHeartBlocks.registerBlock("drop_press", DropPressBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(5.0F, 9.0F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        PRESS_DIE = VoidHeartBlocks.registerBlock("press_die", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(5.0F, 9.0F), true);
        CONVEYOR = VoidHeartBlocks.registerBlock("conveyor", ConveyorBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CHAIN)
                .strength(2.0F, 6.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);

        VoidHeartTiles.registerTile(DROP_PRESS_TILE = FabricBlockEntityTypeBuilder.create(DropPressTile::new, DROP_PRESS).build(), "drop_press");
    }
}
