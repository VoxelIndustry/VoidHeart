package net.voxelindustry.voidheart.common.content.rime;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Rime Bastion, a border keep frozen into black ice in the void's dungeons, and its hazards: icicles, draft breaches and frozen effigies.
 */
public final class RimeContent
{
    public static Block RIME_STONE;
    public static Block RIME_STONE_BRICKS;
    public static Block RIME_STONE_BRICKS_STAIRS;
    public static Block RIME_STONE_BRICKS_SLAB;
    public static Block RIME_STONE_BRICKS_WALL;
    public static Block CRACKED_RIME_STONE_BRICKS;
    public static Block FROSTED_RIME_STONE_BRICKS;
    public static Block CHISELED_RIME_STONE;
    public static Block POLISHED_RIME_STONE;
    public static Block RIME_FLAGSTONES;
    public static Block RIME_STONE_PILLAR;
    public static Block VOID_ICE;
    public static Block RIME_CRUST;
    public static Block ICICLE;
    public static Block BREACH;
    public static Block FROZEN_EFFIGY;

    public static BlockEntityType<RimeIcicleTile> ICICLE_TILE;
    public static BlockEntityType<RimeBreachTile> BREACH_TILE;
    public static BlockEntityType<FrozenEffigyTile> EFFIGY_TILE;

    public static EntityType<LooseIcicle> LOOSE_ICICLE;

    public static SimpleParticleType FLAKE_PARTICLE;
    public static SimpleParticleType GUST_PARTICLE;
    public static SimpleParticleType HAZE_PARTICLE;
    public static SimpleParticleType GLINT_PARTICLE;

    private RimeContent()
    {
    }

    public static void register()
    {
        RIME_STONE = stone("rime_stone", Block::new);
        RIME_STONE_BRICKS = stone("rime_stone_bricks", Block::new);
        RIME_STONE_BRICKS_STAIRS = VoidHeartBlocks.registerBlock("rime_stone_bricks_stairs",
                properties -> new CustomStairsBlock(RIME_STONE_BRICKS.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(RIME_STONE_BRICKS), true);
        RIME_STONE_BRICKS_SLAB = VoidHeartBlocks.registerBlock("rime_stone_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(RIME_STONE_BRICKS), true);
        RIME_STONE_BRICKS_WALL = VoidHeartBlocks.registerBlock("rime_stone_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(RIME_STONE_BRICKS), true);
        CRACKED_RIME_STONE_BRICKS = stone("cracked_rime_stone_bricks", Block::new);
        FROSTED_RIME_STONE_BRICKS = stone("frosted_rime_stone_bricks", Block::new);
        CHISELED_RIME_STONE = stone("chiseled_rime_stone", Block::new);
        POLISHED_RIME_STONE = stone("polished_rime_stone", Block::new);
        RIME_FLAGSTONES = stone("rime_flagstones", Block::new);
        RIME_STONE_PILLAR = stone("rime_stone_pillar", RotatedPillarBlock::new);

        VOID_ICE = VoidHeartBlocks.registerBlock("void_ice", VoidIceBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.CHIME)
                .requiresCorrectToolForDrops()
                .friction(0.98F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .sound(SoundType.GLASS)
                .strength(1.5F, 6.0F), true);
        RIME_CRUST = VoidHeartBlocks.registerBlock("rime_crust", RimeCrustBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .replaceable()
                .noOcclusion()
                .sound(SoundType.SNOW)
                .strength(0.1F), true);

        ICICLE = VoidHeartBlocks.registerBlock("rime_icicle", RimeIcicleBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.ICE)
                .noOcclusion()
                .dynamicShape()
                .pushReaction(PushReaction.POPPED)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .sound(SoundType.GLASS)
                .strength(0.4F), true);
        BREACH = VoidHeartBlocks.registerBlock("rime_breach", RimeBreachBlock::new, BlockBehaviour.Properties.ofFullCopy(RIME_STONE_BRICKS), true);
        FROZEN_EFFIGY = VoidHeartBlocks.registerBlock("frozen_effigy", FrozenEffigyBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.ICE)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false)
                .sound(SoundType.GLASS)
                .strength(0.6F), true);

        VoidHeartTiles.registerTile(ICICLE_TILE = FabricBlockEntityTypeBuilder.create(RimeIcicleTile::new, ICICLE).build(), "rime_icicle");
        VoidHeartTiles.registerTile(BREACH_TILE = FabricBlockEntityTypeBuilder.create(RimeBreachTile::new, BREACH).build(), "rime_breach");
        VoidHeartTiles.registerTile(EFFIGY_TILE = FabricBlockEntityTypeBuilder.create(FrozenEffigyTile::new, FROZEN_EFFIGY).build(), "frozen_effigy");

        var icicleKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "loose_icicle"));
        LOOSE_ICICLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, icicleKey,
                EntityType.Builder.<LooseIcicle>of(LooseIcicle::new, MobCategory.MISC)
                        .sized(0.5F, 1)
                        .clientTrackingRange(8)
                        .updateInterval(1)
                        .fireImmune()
                        .noSave()
                        .noSummon()
                        .noLootTable()
                        .build(icicleKey));

        FLAKE_PARTICLE = particle("rime_flake");
        GUST_PARTICLE = particle("rime_gust");
        HAZE_PARTICLE = particle("rime_haze");
        GLINT_PARTICLE = particle("rime_glint");
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }

    private static Block stone(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.5F, 6.0F), true);
    }
}
