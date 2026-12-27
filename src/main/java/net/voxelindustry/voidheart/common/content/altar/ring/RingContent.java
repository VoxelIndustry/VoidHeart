package net.voxelindustry.voidheart.common.content.altar.ring;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * Startup registrar for the Accretion Ring raised over a Void Altar.
 */
public final class RingContent
{
    private static final int WORKING_LIGHT = 9;

    public static Block ACCRETION_RING;

    private RingContent()
    {
    }

    public static void register()
    {
        ACCRETION_RING = VoidHeartBlocks.registerBlock("accretion_ring", AccretionRingBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 9F)
                .noOcclusion()
                // A piston would carry a formed piece off still shaped and lit as one
                .pushReaction(PushReaction.IMMOVEABLE)
                .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? WORKING_LIGHT : 0)
                .sound(SoundType.DEEPSLATE_TILES), true);
    }
}
