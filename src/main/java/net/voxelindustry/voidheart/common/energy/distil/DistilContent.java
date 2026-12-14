package net.voxelindustry.voidheart.common.energy.distil;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * Startup registrar for the Distilling Pit, called once by EnergySetup since it runs on void energy.
 */
public final class DistilContent
{
    public static Block PIT_CURB;
    public static Block PIT_HEAD;
    public static Block CONDENSING_COIL;
    public static Block PIT_TAP;

    public static BlockEntityType<PitHeadTile> PIT_HEAD_TILE;
    public static BlockEntityType<PitTapTile>  PIT_TAP_TILE;

    private DistilContent()
    {
    }

    private static BlockBehaviour.Properties voidstone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F, 6.0F)
                .sound(SoundType.STONE);
    }

    public static void register()
    {
        PIT_CURB = VoidHeartBlocks.registerBlock("pit_curb", Block::new, voidstone(), true);
        PIT_HEAD = VoidHeartBlocks.registerBlock("pit_head", PitHeadBlock::new, voidstone(), true);
        CONDENSING_COIL = VoidHeartBlocks.registerBlock("condensing_coil", Block::new, voidstone().sound(SoundType.AMETHYST), true);
        PIT_TAP = VoidHeartBlocks.registerBlock("pit_tap", PitTapBlock::new, voidstone(), true);

        VoidHeartTiles.registerTile(PIT_HEAD_TILE = FabricBlockEntityTypeBuilder.create(PitHeadTile::new, PIT_HEAD).build(), "pit_head");
        VoidHeartTiles.registerTile(PIT_TAP_TILE = FabricBlockEntityTypeBuilder.create(PitTapTile::new, PIT_TAP).build(), "pit_tap");
    }

    public static void registerCommands(com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> energy)
    {
        DistilCommands.register(energy);
    }
}
