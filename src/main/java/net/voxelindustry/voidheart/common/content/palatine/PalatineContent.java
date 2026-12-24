package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * What the palatine halls are built of: dark ashlar and its stairs, floors of mosaic, stone carved with bands and glyphs, reeded stone, malachite,
 * dark metal, obsidian glass, the conduits' darker glass, strips of dark glass threaded with light and empty sockets. All of it can be broken, and the halls knit it back.
 */
public final class PalatineContent
{
    /** How far a light strip lights the stone round it: enough to read a floor beside it, never enough to light a hall. */
    public static final int STRIP_LIGHT = 9;

    public static Block STONE;
    public static Block STAIRS;
    public static Block GLASS;
    public static Block CONDUIT;
    public static Block LIGHT;
    public static Block GREEN;
    public static Block SOCKET;
    public static Block MOSAIC;
    public static Block MOSAIC_SLATE;
    public static Block MOSAIC_GREEN;
    public static Block CARVED;
    public static Block CARVED_DARK;
    public static Block GLYPH;
    public static Block REEDED;
    public static Block METAL;
    public static Block SHARD;
    public static Block LEAF;
    /** The stone the machines broke, and what is left of a light strip and a glyph in a disruption pylon's field. */
    public static Block CRACKED;
    public static Block SCORCHED;
    public static Block LIGHT_DARK;
    public static Block GLYPH_DARK;

    private PalatineContent()
    {
    }

    public static void register()
    {
        STONE = VoidHeartBlocks.registerBlock("palatine_stone", ModuleBlock.Ashlar::new, stone(MapColor.COLOR_BLACK), true);
        STAIRS = VoidHeartBlocks.registerBlock("palatine_stairs", properties -> new CustomStairsBlock(STONE.defaultBlockState(), properties),
                stone(MapColor.COLOR_BLACK), true);
        GREEN = VoidHeartBlocks.registerBlock("palatine_green", ModuleBlock.Veined::new, stone(MapColor.COLOR_GREEN), true);
        SOCKET = VoidHeartBlocks.registerBlock("palatine_socket", Block::new, stone(MapColor.COLOR_BLACK), true);
        MOSAIC = VoidHeartBlocks.registerBlock("palatine_mosaic", Block::new, stone(MapColor.COLOR_BLACK), true);
        MOSAIC_SLATE = VoidHeartBlocks.registerBlock("palatine_mosaic_slate", Block::new, stone(MapColor.COLOR_GRAY), true);
        MOSAIC_GREEN = VoidHeartBlocks.registerBlock("palatine_mosaic_green", Block::new, stone(MapColor.COLOR_GREEN), true);
        CARVED = VoidHeartBlocks.registerBlock("palatine_carved", CarvedBlock::new, stone(MapColor.COLOR_BLACK), true);
        CARVED_DARK = VoidHeartBlocks.registerBlock("palatine_carved_dark", CarvedBlock::new, stone(MapColor.COLOR_BLACK), true);
        GLYPH = VoidHeartBlocks.registerBlock("palatine_glyph", GlyphBlock::new, stone(MapColor.COLOR_BLACK), true);
        REEDED = VoidHeartBlocks.registerBlock("palatine_reeded", RotatedPillarBlock::new, stone(MapColor.COLOR_BLACK), true);
        METAL = VoidHeartBlocks.registerBlock("palatine_metal", ModuleBlock.Paneled::new, stone(MapColor.COLOR_GRAY).sound(SoundType.NETHERITE_BLOCK), true);
        LEAF = VoidHeartBlocks.registerBlock("palatine_leaf", PalatineLeafBlock::new, stone(MapColor.COLOR_GRAY).sound(SoundType.NETHERITE_BLOCK)
                .isSuffocating((state, level, pos) -> !state.getValue(PalatineLeafBlock.OPEN))
                .isViewBlocking((state, level, pos, box) -> !state.getValue(PalatineLeafBlock.OPEN)), true);
        PalatineLeafBlock.register();
        SHARD = VoidHeartBlocks.registerBlock("palatine_shard", Block::new, stone(MapColor.COLOR_BLACK).sound(SoundType.AMETHYST).strength(6.0F, 12.0F), true);
        // Glass breaks to any tool and drops by hand, as the mod's other glass does, but a pickaxe takes it fastest
        GLASS = VoidHeartBlocks.registerBlock("palatine_glass", TransparentBlock::new, glass(MapColor.COLOR_BLACK), true);
        CONDUIT = VoidHeartBlocks.registerBlock("palatine_conduit", TransparentBlock::new, glass(MapColor.COLOR_GREEN), true);
        LIGHT = VoidHeartBlocks.registerBlock("palatine_light", LightStripBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GREEN)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F)
                .lightLevel(state -> STRIP_LIGHT), true);
        CRACKED = VoidHeartBlocks.registerBlock("palatine_cracked", Block::new, stone(MapColor.COLOR_BLACK), true);
        SCORCHED = VoidHeartBlocks.registerBlock("palatine_scorched", Block::new, stone(MapColor.COLOR_BLACK), true);
        GLYPH_DARK = VoidHeartBlocks.registerBlock("palatine_glyph_dark", GlyphBlock::new, stone(MapColor.COLOR_BLACK), true);
        LIGHT_DARK = VoidHeartBlocks.registerBlock("palatine_light_dark", LightStripBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F), true);
        net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.register();
        net.voxelindustry.voidheart.common.world.palatine.HorizonKey.install();
        net.voxelindustry.voidheart.common.world.palatine.AbyssFall.register();
        PalatineLiquids.register();
        net.voxelindustry.voidheart.common.content.palatine.reliquary.Reliquaries.register();
        net.voxelindustry.voidheart.common.content.palatine.shard.Splinters.register();
        net.voxelindustry.voidheart.common.content.palatine.stele.Steles.register();
        net.voxelindustry.voidheart.common.content.palatine.balance.Balances.register();
        net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks.register();
        net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent.registerBlocks();
        net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent.registerBlocks();
        net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.register();
        net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses.register();
    }

    private static BlockBehaviour.Properties stone(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.POLISHED_DEEPSLATE)
                .strength(3.5F, 9.0F);
    }

    private static BlockBehaviour.Properties glass(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.9F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false);
    }
}
