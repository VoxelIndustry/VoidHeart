package net.voxelindustry.voidheart.common.content.saltpits;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Salt Pits, a salt mine sunk whole into the void's rock, and its hazards: rotten scaffolding, runaway ore carts and firedamp.
 */
public final class SaltPitsContent
{
    /** Salt a wraith can't cross, so it only comes through the seams of plain rock between the halls. */
    public static final TagKey<Block> WRAITH_PROOF = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "wraith_proof"));
    public static final ResourceKey<DamageType> CART_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "runaway_cart"));
    public static final ResourceKey<DamageType> FIREDAMP_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "firedamp"));

    /** Lamplit salt gives off a little light of its own, so the walls seem to glow around a lamp without reading as a light block. */
    public static final int GLOW_LIGHT = 5;
    public static final int CHANDELIER_LIGHT = 12;

    public static Block ROCK_SALT;
    public static Block PIT_ROCK;
    public static Block SALT_BRICKS;
    public static Block SALT_BRICK_STAIRS;
    public static Block SALT_BRICK_SLAB;
    public static Block SALT_BRICK_WALL;
    public static Block CUT_SALT;
    public static Block CARVED_SALT;
    public static Block SALT_PILLAR;
    public static Block SALT_GLOW;
    public static Block SALT_CHANDELIER;
    public static Block ROTTEN_TIMBER;
    public static Block ORE_CART;
    public static Block CART_WRECK;
    public static Block SPILLED_ORE;
    public static Block FIREDAMP_SEEP;

    public static Item COVETOUS_COPPER_NUGGET;

    public static BlockEntityType<OreCartTile> ORE_CART_TILE;
    public static BlockEntityType<FiredampTile> FIREDAMP_TILE;

    public static EntityType<FallingTimber> FALLING_TIMBER;
    public static EntityType<RunawayCart> RUNAWAY_CART;

    public static SimpleParticleType DUST_PARTICLE;
    public static SimpleParticleType SHIMMER_PARTICLE;
    public static SimpleParticleType FLAME_PARTICLE;
    public static SimpleParticleType SPARK_PARTICLE;

    private SaltPitsContent()
    {
    }

    public static void register()
    {
        ROCK_SALT = salt("rock_salt", Block::new);
        PIT_ROCK = VoidHeartBlocks.registerBlock("pit_rock", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE)
                .strength(2.0F, 6.0F), true);
        SALT_BRICKS = salt("salt_bricks", Block::new);
        SALT_BRICK_STAIRS = VoidHeartBlocks.registerBlock("salt_brick_stairs",
                properties -> new CustomStairsBlock(SALT_BRICKS.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(SALT_BRICKS), true);
        SALT_BRICK_SLAB = VoidHeartBlocks.registerBlock("salt_brick_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(SALT_BRICKS), true);
        SALT_BRICK_WALL = VoidHeartBlocks.registerBlock("salt_brick_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(SALT_BRICKS), true);
        CUT_SALT = salt("cut_salt", Block::new);
        CARVED_SALT = salt("carved_salt", Block::new);
        SALT_PILLAR = salt("salt_pillar", RotatedPillarBlock::new);
        SALT_GLOW = VoidHeartBlocks.registerBlock("salt_glow", Block::new, saltProperties().lightLevel(state -> GLOW_LIGHT), true);
        SALT_CHANDELIER = VoidHeartBlocks.registerBlock("salt_chandelier", SaltChandelierBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .noOcclusion()
                .pushReaction(PushReaction.POPPED)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .lightLevel(state -> CHANDELIER_LIGHT)
                .sound(SoundType.CALCITE)
                .strength(0.6F), true);

        ROTTEN_TIMBER = VoidHeartBlocks.registerBlock("rotten_timber", RottenTimberBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.PODZOL)
                .instrument(NoteBlockInstrument.BASS)
                .isValidSpawn(VoidHeartBlocks::never)
                .sound(SoundType.WOOD)
                .strength(0.4F)
                .ignitedByLava(), true);
        ORE_CART = VoidHeartBlocks.registerBlock("ore_cart", OreCartBlock::new, propProperties(MapColor.COLOR_BROWN, SoundType.WOOD).strength(1.0F), true);
        CART_WRECK = VoidHeartBlocks.registerBlock("cart_wreck", SaltPitsPropBlock::wreck, propProperties(MapColor.COLOR_BROWN, SoundType.WOOD).strength(0.8F), true);
        SPILLED_ORE = VoidHeartBlocks.registerBlock("spilled_ore", SaltPitsPropBlock::ore, propProperties(MapColor.COLOR_ORANGE, SoundType.GRAVEL).strength(0.5F), true);
        FIREDAMP_SEEP = VoidHeartBlocks.registerBlock("firedamp_seep", FiredampSeepBlock::new, saltProperties(), false);

        COVETOUS_COPPER_NUGGET = VoidHeartItems.registerItem("covetous_copper_nugget", Item::new);

        VoidHeartTiles.registerTile(ORE_CART_TILE = FabricBlockEntityTypeBuilder.create(OreCartTile::new, ORE_CART).build(), "ore_cart");
        VoidHeartTiles.registerTile(FIREDAMP_TILE = FabricBlockEntityTypeBuilder.create(FiredampTile::new, FIREDAMP_SEEP).build(), "firedamp_seep");

        var timberKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "falling_timber"));
        FALLING_TIMBER = Registry.register(BuiltInRegistries.ENTITY_TYPE, timberKey,
                EntityType.Builder.<FallingTimber>of(FallingTimber::new, MobCategory.MISC)
                        .sized(0.98F, 0.98F)
                        .clientTrackingRange(8)
                        .updateInterval(2)
                        .noSave()
                        .noSummon()
                        .noLootTable()
                        .build(timberKey));
        var cartKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "runaway_cart"));
        RUNAWAY_CART = Registry.register(BuiltInRegistries.ENTITY_TYPE, cartKey,
                EntityType.Builder.<RunawayCart>of(RunawayCart::new, MobCategory.MISC)
                        .sized(0.98F, 0.8F)
                        .clientTrackingRange(10)
                        .updateInterval(1)
                        .fireImmune()
                        .noSave()
                        .noSummon()
                        .noLootTable()
                        .build(cartKey));

        DUST_PARTICLE = particle("salt_dust");
        SHIMMER_PARTICLE = particle("firedamp_shimmer");
        FLAME_PARTICLE = particle("firedamp_flame");
        SPARK_PARTICLE = particle("cart_spark");
    }

    private static SimpleParticleType particle(String name)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(false));
    }

    private static BlockBehaviour.Properties saltProperties()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CALCITE)
                .strength(1.2F, 6.0F);
    }

    private static Block salt(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory)
    {
        return VoidHeartBlocks.registerBlock(name, factory, saltProperties(), true);
    }

    private static BlockBehaviour.Properties propProperties(MapColor color, SoundType sound)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .noOcclusion()
                .pushReaction(PushReaction.POPPED)
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .sound(sound);
    }
}
