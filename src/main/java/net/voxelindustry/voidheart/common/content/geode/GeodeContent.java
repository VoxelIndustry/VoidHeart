package net.voxelindustry.voidheart.common.content.geode;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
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
 * The blocks of the Geode Reliquary, an Art Nouveau city split open by geodes of azurium and rubrum in the void's dungeons, and its hazards: resonant
 * crystal that shatters in a chain, singing crystals that sway the view, and floors of crystal spikes.
 */
public final class GeodeContent
{
    public static final ResourceKey<DamageType> SHATTER_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "resonant_shatter"));
    public static final ResourceKey<DamageType> SPIKES_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "crystal_spikes"));

    private static final int CLUSTER_LIGHT = 9;
    private static final int RESONANT_LIGHT = 5;
    private static final int SPIKES_LIGHT = 3;

    public static Block NOUVEAU_STONE;
    public static Block NOUVEAU_STONE_BRICKS;
    public static Block NOUVEAU_STONE_BRICK_STAIRS;
    public static Block NOUVEAU_STONE_BRICK_SLAB;
    public static Block NOUVEAU_STONE_BRICK_WALL;
    public static Block CARVED_NOUVEAU_STONE;
    public static Block NOUVEAU_STONE_PILLAR;
    public static Block GREEN_BRONZE;
    public static Block CANOPY_GLASS;
    public static Block CANOPY_GLASS_PANE;
    public static Block MOSAIC_TILE;
    public static Block BROKEN_MOSAIC_TILE;
    public static Block GEODE_RIND;
    public static Block GEODE_CLUSTER;
    public static Block RESONANT_CRYSTAL;
    public static Block SINGING_CRYSTAL;
    public static Block CRYSTAL_SPIKES;

    public static BlockEntityType<SingingCrystalTile> SINGING_TILE;

    public static SoundEvent AMBIENT_LOOP;
    public static SoundEvent AMBIENT_MOOD;
    public static SoundEvent AMBIENT_ADDITIONS;
    public static SoundEvent RESONANT_RING;
    public static SoundEvent RESONANT_SHATTER;
    public static SoundEvent SINGING_HUM;

    public static SimpleParticleType AZURIUM_SPARKLE;
    public static SimpleParticleType RUBRUM_SPARKLE;
    public static SimpleParticleType AZURIUM_SHARD;
    public static SimpleParticleType RUBRUM_SHARD;

    private GeodeContent()
    {
    }

    public static void register()
    {
        NOUVEAU_STONE = stone("nouveau_stone", Block::new);
        NOUVEAU_STONE_BRICKS = stone("nouveau_stone_bricks", Block::new);
        NOUVEAU_STONE_BRICK_STAIRS = VoidHeartBlocks.registerBlock("nouveau_stone_brick_stairs",
                properties -> new CustomStairsBlock(NOUVEAU_STONE_BRICKS.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(NOUVEAU_STONE_BRICKS), true);
        NOUVEAU_STONE_BRICK_SLAB = VoidHeartBlocks.registerBlock("nouveau_stone_brick_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(NOUVEAU_STONE_BRICKS), true);
        NOUVEAU_STONE_BRICK_WALL = VoidHeartBlocks.registerBlock("nouveau_stone_brick_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(NOUVEAU_STONE_BRICKS), true);
        CARVED_NOUVEAU_STONE = stone("carved_nouveau_stone", Block::new);
        NOUVEAU_STONE_PILLAR = stone("nouveau_stone_pillar", RotatedPillarBlock::new);
        GREEN_BRONZE = VoidHeartBlocks.registerBlock("green_bronze", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WARPED_NYLIUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.COPPER)
                .strength(3F, 6.0F), true);
        CANOPY_GLASS = VoidHeartBlocks.registerBlock("canopy_glass", TransparentBlock::new, glass(), true);
        CANOPY_GLASS_PANE = VoidHeartBlocks.registerBlock("canopy_glass_pane", IronBarsBlock::new, glass(), true);
        MOSAIC_TILE = stone("mosaic_tile", Block::new);
        BROKEN_MOSAIC_TILE = stone("broken_mosaic_tile", Block::new);
        GEODE_RIND = VoidHeartBlocks.registerBlock("geode_rind", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.TUFF)
                .strength(2F, 6.0F), true);

        GEODE_CLUSTER = VoidHeartBlocks.registerBlock("geode_cluster", GeodeClusterBlock::new, crystal(state -> CLUSTER_LIGHT)
                .sound(SoundType.AMETHYST_CLUSTER)
                .strength(1.5F), true);
        RESONANT_CRYSTAL = VoidHeartBlocks.registerBlock("resonant_crystal", ResonantCrystalBlock::new, crystal(state -> RESONANT_LIGHT)
                .sound(SoundType.AMETHYST_CLUSTER)
                .strength(0.3F, 0.3F), true);
        SINGING_CRYSTAL = VoidHeartBlocks.registerBlock("singing_crystal", SingingCrystalBlock::new, crystal(SingingCrystalBlock::light)
                .sound(SoundType.AMETHYST)
                .strength(0.5F, 0.3F), true);
        CRYSTAL_SPIKES = VoidHeartBlocks.registerBlock("crystal_spikes", CrystalSpikesBlock::new, crystal(state -> SPIKES_LIGHT)
                .noCollision()
                .sound(SoundType.SMALL_AMETHYST_BUD)
                .strength(0.8F), true);

        VoidHeartTiles.registerTile(SINGING_TILE = FabricBlockEntityTypeBuilder.create(SingingCrystalTile::new, SINGING_CRYSTAL).build(), "singing_crystal");

        AMBIENT_LOOP = sound("ambient.geode.loop");
        AMBIENT_MOOD = sound("ambient.geode.mood");
        AMBIENT_ADDITIONS = sound("ambient.geode.additions");
        RESONANT_RING = sound("block.resonant_crystal.ring");
        RESONANT_SHATTER = sound("block.resonant_crystal.shatter");
        SINGING_HUM = sound("block.singing_crystal.hum");

        AZURIUM_SPARKLE = particle("azurium_sparkle");
        RUBRUM_SPARKLE = particle("rubrum_sparkle");
        AZURIUM_SHARD = particle("azurium_shard");
        RUBRUM_SHARD = particle("rubrum_shard");

        GeodeHazards.register();
    }

    public static SimpleParticleType sparkleParticle(GeodeCrystal crystal)
    {
        return crystal == GeodeCrystal.AZURIUM ? AZURIUM_SPARKLE : RUBRUM_SPARKLE;
    }

    public static SimpleParticleType shardParticle(GeodeCrystal crystal)
    {
        return crystal == GeodeCrystal.AZURIUM ? AZURIUM_SHARD : RUBRUM_SHARD;
    }

    private static BlockBehaviour.Properties crystal(java.util.function.ToIntFunction<net.minecraft.world.level.block.state.BlockState> light)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .noOcclusion()
                .lightLevel(light)
                .pushReaction(PushReaction.POPPED)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties glass()
    {
        return BlockBehaviour.Properties.of()
                .instrument(NoteBlockInstrument.HAT)
                .strength(0.3F)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false);
    }

    private static Block stone(String name, Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CALCITE)
                .strength(1.5F, 6.0F), true);
    }

    private static SoundEvent sound(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }
}
