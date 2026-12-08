package net.voxelindustry.voidheart.common.content.monastery;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Windward Monastery, rock-pillar monasteries adrift in cloud in the void's dungeons: their conglomerate, whitewash, red tile and
 * weathered timber, the icons of their chapels, the nets under their edges, and their hazards: crumbling ledges and the bell yokes that keep the wind.
 */
public final class MonasteryContent
{
    public static Block PILLAR_ROCK;
    public static Block PILLAR_ROCK_STAIRS;
    public static Block PILLAR_ROCK_SLAB;
    public static Block PILLAR_ROCK_WALL;
    public static Block CRUMBLING_ROCK;
    public static Block PILLAR_FLAGSTONES;
    public static Block WHITEWASH;
    public static Block STAINED_WHITEWASH;
    public static Block FLAKING_WHITEWASH;
    public static Block ROOF_TILES;
    public static Block ROOF_TILE_STAIRS;
    public static Block ROOF_TILE_SLAB;
    public static Block GALLERY_PLANKS;
    public static Block GALLERY_BEAM;
    public static Block GALLERY_FENCE;
    public static Block ICON_PANEL;
    public static Block NETTING;
    public static Block BELL_YOKE;

    public static BlockEntityType<BellYokeTile> YOKE_TILE;

    public static SimpleParticleType GUST_STREAK_PARTICLE;
    public static SimpleParticleType STREAMER_PARTICLE;

    private MonasteryContent()
    {
    }

    public static void register()
    {
        PILLAR_ROCK = stone("pillar_rock", Block::new);
        PILLAR_ROCK_STAIRS = VoidHeartBlocks.registerBlock("pillar_rock_stairs",
                properties -> new CustomStairsBlock(PILLAR_ROCK.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(PILLAR_ROCK), true);
        PILLAR_ROCK_SLAB = VoidHeartBlocks.registerBlock("pillar_rock_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(PILLAR_ROCK), true);
        PILLAR_ROCK_WALL = VoidHeartBlocks.registerBlock("pillar_rock_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(PILLAR_ROCK), true);
        CRUMBLING_ROCK = stone("crumbling_rock", CrumblingRockBlock::new);
        PILLAR_FLAGSTONES = stone("pillar_flagstones", Block::new);

        WHITEWASH = whitewash("whitewash");
        STAINED_WHITEWASH = whitewash("stained_whitewash");
        FLAKING_WHITEWASH = whitewash("flaking_whitewash");

        ROOF_TILES = VoidHeartBlocks.registerBlock("roof_tiles", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_RED)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DECORATED_POT)
                .strength(1.25F, 4.2F), true);
        ROOF_TILE_STAIRS = VoidHeartBlocks.registerBlock("roof_tile_stairs",
                properties -> new CustomStairsBlock(ROOF_TILES.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(ROOF_TILES), true);
        ROOF_TILE_SLAB = VoidHeartBlocks.registerBlock("roof_tile_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(ROOF_TILES), true);

        GALLERY_PLANKS = timber("gallery_planks", Block::new);
        GALLERY_BEAM = timber("gallery_beam", RotatedPillarBlock::new);
        GALLERY_FENCE = timber("gallery_fence", FenceBlock::new);

        ICON_PANEL = VoidHeartBlocks.registerBlock("icon_panel", IconPanelBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE)
                .instrument(NoteBlockInstrument.BASS)
                .sound(SoundType.WOOD)
                .strength(1.5F, 3.0F), true);
        NETTING = VoidHeartBlocks.registerBlock("netting", NettingBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false)
                .sound(SoundType.WOOL)
                .ignitedByLava()
                .strength(0.6F), true);
        BELL_YOKE = VoidHeartBlocks.registerBlock("bell_yoke", BellYokeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .sound(SoundType.WOOD)
                .strength(2.0F, 3.0F), true);

        VoidHeartTiles.registerTile(YOKE_TILE = FabricBlockEntityTypeBuilder.create(BellYokeTile::new, BELL_YOKE).build(), "bell_yoke");

        GUST_STREAK_PARTICLE = particle("gust_streak");
        STREAMER_PARTICLE = particle("streamer");
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }

    private static Block stone(String name, Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_LIGHT_GRAY)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.5F, 6.0F), true);
    }

    private static Block whitewash(String name)
    {
        return VoidHeartBlocks.registerBlock(name, Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.2F, 6.0F), true);
    }

    private static Block timber(String name, Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_BROWN)
                .instrument(NoteBlockInstrument.BASS)
                .sound(SoundType.WOOD)
                .ignitedByLava()
                .strength(2.0F, 3.0F), true);
    }
}
