package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * The blocks of the Shores' coast: bone sand on the strand, the black glass the surf leaves where it licks it, the ash soil inland and the dark violet rock
 * of the cliffs and of the land's underside. Their textures come from {@code .claude/tools/shores_textures.lua}.
 */
public final class ShoresContent
{
    public static Block BONE_SAND;
    public static Block BLACK_GLASS;
    public static Block ASH_SOIL;
    public static Block SHORE_ROCK;

    private ShoresContent()
    {
    }

    public static void register()
    {
        BONE_SAND = VoidHeartBlocks.registerBlock("bone_sand", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .instrument(NoteBlockInstrument.SNARE)
                .sound(SoundType.SAND)
                .strength(0.5F), true);
        // Glass breaks to any tool and drops by hand, as the mod's other glass does, but a pickaxe takes it fastest
        BLACK_GLASS = VoidHeartBlocks.registerBlock("black_glass", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F), true);
        ASH_SOIL = VoidHeartBlocks.registerBlock("ash_soil", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.GRAVEL)
                .strength(0.6F), true);
        SHORE_ROCK = VoidHeartBlocks.registerBlock("shore_rock", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.TUFF)
                .strength(1.5F, 6.0F), true);
    }
}
