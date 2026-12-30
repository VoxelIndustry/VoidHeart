package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTearBlock;
import net.voxelindustry.voidheart.common.invasion.keep.KeepTearTile;
import net.voxelindustry.voidheart.common.invasion.keep.OutpostBeaconBlock;
import net.voxelindustry.voidheart.common.invasion.keep.OutpostBeaconTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBud;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBudHead;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;
import net.voxelindustry.voidheart.common.invasion.overgrowth.StemCutBlock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.StemCutTile;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Suitor;

import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The first invasion's stage: breaches, their flesh and their creatures, registered once at startup.
 */
public final class InvasionContent
{
    public static Block BREACH_CORE;
    public static Block BREACH_FLESH;
    public static Block BREACH_GRISTLE;
    public static Block BREACH_BONE;
    public static Block BREACH_MEMBRANE;
    public static Block BREACH_BLOAT;
    public static Block RIB_SINEW;
    public static Block RIB_BONE;
    public static Block BREACH_TENTACLE;
    public static Block BREACH_ACID;
    public static Block BREACH_VEIN;
    public static Block BREACH_ARTERY;
    public static Block BREACH_ARTERY_DRAPE;
    public static Block HARVESTED_GROUND;
    /** A keep's walls and courtyard, voidstone worn and fused by the breach they rose over. */
    public static Block KEEP_MASONRY;
    public static Block KEEP_PAVING;
    public static Block BREACH_CAPILLARY;
    public static Block SEVERED_TISSUE;
    public static Block BREACH_PUSTULE;
    public static Block FLESH_NEXUS;
    public static Block KEEP_TEAR;
    public static Block OUTPOST_BEACON;

    public static FlowingFluid ACID;
    public static FlowingFluid ACID_FLOWING;

    public static BlockEntityType<BreachCoreTile> BREACH_CORE_TILE;
    public static BlockEntityType<FleshNexusTile> FLESH_NEXUS_TILE;
    public static BlockEntityType<KeepTearTile> KEEP_TEAR_TILE;
    public static Block                         STEM_CUT;
    public static BlockEntityType<StemCutTile>  STEM_CUT_TILE;
    public static BlockEntityType<OutpostBeaconTile> OUTPOST_BEACON_TILE;

    public static EntityType<Gorger> GORGER;
    public static EntityType<Lamprey> LAMPREY;
    public static EntityType<BreachCocoon> COCOON;
    public static EntityType<TentacleValve> TENTACLE_VALVE;
    public static EntityType<BreachCocoon> ROE;
    public static EntityType<Skate> SKATE;
    public static EntityType<BileTentacle> BILE_TENTACLE;
    public static EntityType<Spreader> SPREADER;
    public static EntityType<GardenBud> GARDEN_BUD;
    public static EntityType<GardenBudHead> GARDEN_BUD_HEAD;
    public static EntityType<Monstrance> MONSTRANCE;
    public static EntityType<Suitor> SUITOR;
    public static EntityType<SleeperPod> SLEEPER_POD;
    public static EntityType<Espalier> ESPALIER;
    public static EntityType<BarrenGraft> BARREN_GRAFT;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioEgg> NUNCIO_EGG;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch> RUNNER;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower> DAUGHTER_FLOWER;
    // A gnat of the swarm over infested ground, spawned by each client for its own clouds
    public static SimpleParticleType SWARM_GNAT;
    public static SimpleParticleType SPORE;
    public static SimpleParticleType SPORE_CLUMP;

    public static final ResourceKey<DamageType> PUSTULE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "pustule"));

    private static Set<Block> flesh = Set.of();

    private InvasionContent()
    {
    }

    /** Mined as the voidstone bricks it was cut from, so a keep comes down no slower than a wall a player built. */
    private static BlockBehaviour.Properties keepStone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.5F, 6.0F);
    }

    public static void register()
    {
        Changelings.register();
        net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures.register();
        SWARM_GNAT = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "swarm_gnat"), FabricParticleTypes.simple(true));
        SPORE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "spore"), FabricParticleTypes.simple(false));
        SPORE_CLUMP = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, "spore_clump"), FabricParticleTypes.simple(true));
        var coreId = Identifier.fromNamespaceAndPath(MODID, "breach_core");
        BREACH_CORE = Registry.register(BuiltInRegistries.BLOCK, coreId, new BreachCoreBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3600000)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.SCULK)
                .setId(ResourceKey.create(Registries.BLOCK, coreId))));

        BREACH_FLESH = VoidHeartBlocks.registerBlock("breach_flesh", BreachFleshBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_NYLIUM)
                .sound(SoundType.MUD)
                .strength(0.8F, 2F), true);
        BREACH_GRISTLE = VoidHeartBlocks.registerBlock("breach_gristle", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .sound(SoundType.MUD_BRICKS)
                .strength(1.4F, 4F), true);
        BREACH_BONE = VoidHeartBlocks.registerBlock("breach_bone", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .sound(SoundType.BONE_BLOCK)
                .strength(1.6F, 4F), true);
        BREACH_MEMBRANE = VoidHeartBlocks.registerBlock("breach_membrane", TransparentBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PINK)
                .sound(SoundType.HONEY_BLOCK)
                .strength(0.4F)
                .noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false), true);
        // The raft laid over water: mined, it leaves water behind
        BREACH_BLOAT = VoidHeartBlocks.registerBlock("breach_bloat", BreachBloatBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .sound(SoundType.MUD)
                .strength(0.6F, 2F), true);
        // Ribs can't be mined: blows harm the whole rib, which falls once broken
        RIB_SINEW = VoidHeartBlocks.registerBlock("rib_sinew", BreachRibBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .sound(SoundType.SCULK)
                .strength(-1F, 30F), true);
        RIB_BONE = VoidHeartBlocks.registerBlock("rib_bone", BreachRibBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ)
                .sound(SoundType.BONE_BLOCK)
                .strength(-1F, 30F), true);

        BREACH_TENTACLE = VoidHeartBlocks.registerBlock("breach_tentacle", RotatedPillarBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .sound(SoundType.SCULK)
                .strength(3F, 8F), true);

        BREACH_VEIN = VoidHeartBlocks.registerBlock("breach_vein", BreachVeinBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_NYLIUM)
                .replaceable()
                .noCollision()
                .strength(0.2F)
                .sound(SoundType.SCULK_VEIN)
                .pushReaction(PushReaction.POPPED), true);

        BREACH_ARTERY = VoidHeartBlocks.registerBlock("breach_artery", BreachArteryBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_NYLIUM)
                .noOcclusion()
                .strength(0.8F)
                .sound(SoundType.SLIME_BLOCK)
                .pushReaction(PushReaction.POPPED), false);

        BREACH_ARTERY_DRAPE = VoidHeartBlocks.registerBlock("breach_artery_drape", BreachArteryDrapeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_NYLIUM)
                .noOcclusion()
                .noCollision()
                .strength(0.8F)
                .sound(SoundType.SLIME_BLOCK)
                .pushReaction(PushReaction.POPPED), false);

        HARVESTED_GROUND = VoidHeartBlocks.registerBlock("harvested_ground", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(0.6F)
                .sound(SoundType.SUSPICIOUS_GRAVEL), true);
        KEEP_MASONRY = VoidHeartBlocks.registerBlock("keep_masonry", Block::new, keepStone(), true);
        KEEP_PAVING = VoidHeartBlocks.registerBlock("keep_paving", Block::new, keepStone(), true);

        BREACH_CAPILLARY = VoidHeartBlocks.registerBlock("breach_capillary", BreachCapillaryBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .noOcclusion()
                .strength(1F)
                .sound(SoundType.SCULK), false);

        // A severed sky tentacle's fallen lumps, rotting where they lie
        SEVERED_TISSUE = VoidHeartBlocks.registerBlock("severed_tissue", SeveredTissueBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_STEM)
                .randomTicks()
                .strength(1.2F, 3F)
                .sound(SoundType.MUD), true);

        var pustuleId = Identifier.fromNamespaceAndPath(MODID, "breach_pustule");
        BREACH_PUSTULE = Registry.register(BuiltInRegistries.BLOCK, pustuleId, new BreachPustuleBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_YELLOW)
                .noCollision()
                .strength(0.2F)
                .randomTicks()
                .sound(SoundType.HONEY_BLOCK)
                .lightLevel(state -> state.getValue(BreachPustuleBlock.PRIMED) ? 7 : BreachPustuleBlock.isRipe(state) ? 3 : 0)
                .pushReaction(PushReaction.POPPED)
                .noLootTable()
                .setId(ResourceKey.create(Registries.BLOCK, pustuleId))));

        ACID = Registry.register(BuiltInRegistries.FLUID, Identifier.fromNamespaceAndPath(MODID, "breach_acid"), new BreachAcidFluid.Source());
        ACID_FLOWING = Registry.register(BuiltInRegistries.FLUID, Identifier.fromNamespaceAndPath(MODID, "flowing_breach_acid"), new BreachAcidFluid.Flowing());
        var acidId = Identifier.fromNamespaceAndPath(MODID, "breach_acid");
        BREACH_ACID = Registry.register(BuiltInRegistries.BLOCK, acidId, new BreachAcidBlock(ACID, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GREEN)
                .replaceable()
                .noCollision()
                .strength(100)
                .lightLevel(state -> 3)
                .pushReaction(PushReaction.POPPED)
                .noLootTable()
                .liquid()
                .sound(SoundType.EMPTY)
                .setId(ResourceKey.create(Registries.BLOCK, acidId))));

        var nexusId = Identifier.fromNamespaceAndPath(MODID, "flesh_nexus");
        FLESH_NEXUS = Registry.register(BuiltInRegistries.BLOCK, nexusId, new FleshNexusBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.CRIMSON_NYLIUM)
                .strength(6F, 12F)
                .sound(SoundType.SCULK_CATALYST)
                .lightLevel(state -> 6)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noLootTable()
                .setId(ResourceKey.create(Registries.BLOCK, nexusId))));

        flesh = Set.of(BREACH_CORE, BREACH_FLESH, BREACH_GRISTLE, BREACH_BONE, BREACH_MEMBRANE, BREACH_BLOAT, RIB_SINEW, RIB_BONE, BREACH_TENTACLE, BREACH_VEIN,
                BREACH_PUSTULE, FLESH_NEXUS);

        VoidHeartTiles.registerTile(BREACH_CORE_TILE = FabricBlockEntityTypeBuilder.create(BreachCoreTile::new, BREACH_CORE).build(), "breach_core");
        VoidHeartTiles.registerTile(FLESH_NEXUS_TILE = FabricBlockEntityTypeBuilder.create(FleshNexusTile::new, FLESH_NEXUS).build(), "flesh_nexus");

        var tearId = Identifier.fromNamespaceAndPath(MODID, "keep_tear");
        KEEP_TEAR = Registry.register(BuiltInRegistries.BLOCK, tearId, new KeepTearBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3600000)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.CHAIN)
                .setId(ResourceKey.create(Registries.BLOCK, tearId))));
        VoidHeartTiles.registerTile(KEEP_TEAR_TILE = FabricBlockEntityTypeBuilder.create(KeepTearTile::new, KEEP_TEAR).build(),
                "keep_tear");

        // Where a taken Barren graft is cut into its stem: seen and felt by nobody, there for relays alone
        var stemCutId = Identifier.fromNamespaceAndPath(MODID, "stem_cut");
        STEM_CUT = Registry.register(BuiltInRegistries.BLOCK, stemCutId, new StemCutBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.NONE)
                .strength(-1, 3600000)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .randomTicks()
                .pushReaction(PushReaction.IMMOVEABLE)
                .setId(ResourceKey.create(Registries.BLOCK, stemCutId))));
        VoidHeartTiles.registerTile(STEM_CUT_TILE = FabricBlockEntityTypeBuilder.create(StemCutTile::new, STEM_CUT).build(), "stem_cut");

        // An outpost's beacon: iron-hard, dropping nothing, its outpost falling as it breaks
        var beaconId = Identifier.fromNamespaceAndPath(MODID, "outpost_beacon");
        OUTPOST_BEACON = Registry.register(BuiltInRegistries.BLOCK, beaconId, new OutpostBeaconBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(5F, 6F)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .lightLevel(state -> 15)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.LANTERN)
                .setId(ResourceKey.create(Registries.BLOCK, beaconId))));
        VoidHeartTiles.registerTile(OUTPOST_BEACON_TILE = FabricBlockEntityTypeBuilder.create(OutpostBeaconTile::new, OUTPOST_BEACON).build(),
                "outpost_beacon");

        var gorgerKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "gorger"));
        GORGER = Registry.register(BuiltInRegistries.ENTITY_TYPE, gorgerKey, EntityType.Builder.of(Gorger::new, MobCategory.MONSTER)
                .sized(0.8F, 0.55F)
                .eyeHeight(0.35F)
                .clientTrackingRange(10)
                .build(gorgerKey));
        FabricDefaultAttributeRegistry.register(GORGER, Gorger.createAttributes());

        var lampreyKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "lamprey"));
        LAMPREY = Registry.register(BuiltInRegistries.ENTITY_TYPE, lampreyKey, EntityType.Builder.of(Lamprey::new, MobCategory.MONSTER)
                .sized(0.7F, 0.45F)
                .eyeHeight(0.25F)
                .clientTrackingRange(10)
                .build(lampreyKey));
        FabricDefaultAttributeRegistry.register(LAMPREY, Lamprey.createAttributes());

        var cocoonKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "breach_cocoon"));
        COCOON = Registry.register(BuiltInRegistries.ENTITY_TYPE, cocoonKey, EntityType.Builder.of(BreachCocoon::new, MobCategory.MONSTER)
                .sized(0.9F, 1.1F)
                .eyeHeight(0.7F)
                .clientTrackingRange(10)
                .build(cocoonKey));
        FabricDefaultAttributeRegistry.register(COCOON, BreachCocoon.createAttributes());

        var valveKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "tentacle_valve"));
        TENTACLE_VALVE = Registry.register(BuiltInRegistries.ENTITY_TYPE, valveKey, EntityType.Builder.of(TentacleValve::new, MobCategory.MISC)
                .sized(0.9F, 1.1F)
                .eyeHeight(0.7F)
                .clientTrackingRange(16)
                .updateInterval(1)
                .build(valveKey));
        FabricDefaultAttributeRegistry.register(TENTACLE_VALVE, TentacleValve.createAttributes());

        // Roe is a cocoon's body under water, its own kind so it is drawn as roe and hatches a skate
        var roeKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "breach_roe"));
        ROE = Registry.register(BuiltInRegistries.ENTITY_TYPE, roeKey, EntityType.Builder.of(BreachCocoon::new, MobCategory.MONSTER)
                .sized(0.9F, 0.9F)
                .eyeHeight(0.45F)
                .clientTrackingRange(10)
                .build(roeKey));
        FabricDefaultAttributeRegistry.register(ROE, BreachCocoon.createAttributes());

        var skateKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "skate"));
        SKATE = Registry.register(BuiltInRegistries.ENTITY_TYPE, skateKey, EntityType.Builder.of(Skate::new, MobCategory.MONSTER)
                .sized(1.3F, 0.45F)
                .eyeHeight(0.3F)
                .clientTrackingRange(10)
                .build(skateKey));
        FabricDefaultAttributeRegistry.register(SKATE, Skate.createAttributes());

        var spreaderKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "spreader"));
        SPREADER = Registry.register(BuiltInRegistries.ENTITY_TYPE, spreaderKey, EntityType.Builder.of(Spreader::new, MobCategory.MONSTER)
                .sized(0.9F, 1.0F)
                .eyeHeight(0.5F)
                .clientTrackingRange(10)
                .build(spreaderKey));
        FabricDefaultAttributeRegistry.register(SPREADER, Spreader.createAttributes());

        var tentacleKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "bile_tentacle"));
        BILE_TENTACLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, tentacleKey, EntityType.Builder.<BileTentacle>of(BileTentacle::new, MobCategory.MISC)
                .sized(0.9F, 2.4F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune()
                .build(tentacleKey));

        var budKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "garden_bud"));
        GARDEN_BUD = Registry.register(BuiltInRegistries.ENTITY_TYPE, budKey, EntityType.Builder.<GardenBud>of(GardenBud::new, MobCategory.MISC)
                .sized(0.8F, 1)
                .clientTrackingRange(10)
                .fireImmune()
                .noSave()
                .build(budKey));
        var headKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "garden_bud_head"));
        GARDEN_BUD_HEAD = Registry.register(BuiltInRegistries.ENTITY_TYPE, headKey, EntityType.Builder.<GardenBudHead>of(GardenBudHead::new, MobCategory.MISC)
                .sized(1, 1)
                .clientTrackingRange(10)
                .fireImmune()
                .noSave()
                .build(headKey));
        var monstranceKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "monstrance"));
        MONSTRANCE = Registry.register(BuiltInRegistries.ENTITY_TYPE, monstranceKey, EntityType.Builder.<Monstrance>of(Monstrance::new, MobCategory.MISC)
                .sized(0.8F, 4)
                .clientTrackingRange(12)
                .fireImmune()
                .noSave()
                .build(monstranceKey));
        var suitorKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "suitor"));
        SUITOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, suitorKey, EntityType.Builder.<Suitor>of(Suitor::new, MobCategory.MISC)
                .sized(0.7F, 0.8F)
                .eyeHeight(0.5F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .build(suitorKey));
        FabricDefaultAttributeRegistry.register(SUITOR, Suitor.createAttributes());
        var podKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "sleeper_pod"));
        SLEEPER_POD = Registry.register(BuiltInRegistries.ENTITY_TYPE, podKey, EntityType.Builder.<SleeperPod>of(SleeperPod::new, MobCategory.MISC)
                .sized(1, 1)
                .clientTrackingRange(10)
                .passengerAttachments(0)
                .fireImmune()
                .build(podKey));
        var espalierKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "espalier"));
        ESPALIER = Registry.register(BuiltInRegistries.ENTITY_TYPE, espalierKey, EntityType.Builder.<Espalier>of(Espalier::new, MobCategory.MISC)
                .sized(1.4F, 3.4F)
                .eyeHeight(3)
                .clientTrackingRange(10)
                .updateInterval(2)
                .fireImmune()
                .build(espalierKey));
        FabricDefaultAttributeRegistry.register(ESPALIER, Espalier.createAttributes());
        var graftKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "barren_graft"));
        BARREN_GRAFT = Registry.register(BuiltInRegistries.ENTITY_TYPE, graftKey, EntityType.Builder.<BarrenGraft>of(BarrenGraft::new, MobCategory.MISC)
                .sized(1.4F, 1.15F)
                .clientTrackingRange(10)
                .fireImmune()
                .noSave()
                .build(graftKey));
        FabricDefaultAttributeRegistry.register(BARREN_GRAFT, BarrenGraft.createAttributes());
        var eggKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "nuncio_egg"));
        NUNCIO_EGG = Registry.register(BuiltInRegistries.ENTITY_TYPE, eggKey, EntityType.Builder.<net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioEgg>of(
                        net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioEgg::new, MobCategory.MISC)
                .sized(0.4F, 0.45F)
                .clientTrackingRange(6)
                .updateInterval(2)
                .noSave()
                .build(eggKey));
        var runnerKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "runner"));
        RUNNER = Registry.register(BuiltInRegistries.ENTITY_TYPE, runnerKey, EntityType.Builder.<net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch>of(
                        net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch::new, MobCategory.MISC)
                .sized(0.4F, 0.4F)
                .clientTrackingRange(12)
                .updateInterval(20)
                .fireImmune()
                .noSave()
                .build(runnerKey));
        var daughterKey = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "daughter_flower"));
        DAUGHTER_FLOWER = Registry.register(BuiltInRegistries.ENTITY_TYPE, daughterKey, EntityType.Builder.<net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower>of(
                        net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower::new, MobCategory.MISC)
                .sized(2.4F, 1.4F)
                .clientTrackingRange(10)
                .fireImmune()
                .noSave()
                .build(daughterKey));

        Breaches.install();
        net.voxelindustry.voidheart.common.invasion.keep.KeepRising.install();
        net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons.install();
        net.voxelindustry.voidheart.common.invasion.keep.army.KeepSortieMarch.install();
        net.voxelindustry.voidheart.common.invasion.keep.KeepHolding.install();
        net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns.install();
        net.voxelindustry.voidheart.common.invasion.keep.KeepOutposts.install();
        net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles.install();
        BreachSkies.install();
        Arteries.install();
        SporeClumps.install();
        CapillaryTowers.install();
        BreachHarvest.install();
        HarvestLift.install();
        TentacleValves.install();
        RibBars.install();
        net.voxelindustry.voidheart.common.invasion.cannon.CannonContent.register();
        Swarm.install();
        net.voxelindustry.voidheart.common.invasion.worm.WormContent.register();
    }

    /**
     * Whether a block is the breach's own, which its flesh leaves be.
     */
    public static boolean isFlesh(Block block)
    {
        return flesh.contains(block);
    }

    /**
     * Whether a block is anything a breach grew: its flesh in all its forms, its arteries, or its bile.
     */
    public static boolean isWork(net.minecraft.world.level.block.state.BlockState state)
    {
        if (flesh.contains(state.getBlock()) || state.is(BREACH_ARTERY) || state.is(BREACH_ARTERY_DRAPE) || state.is(BREACH_CAPILLARY))
            return true;
        var fluid = state.getFluidState().getType();
        return fluid == ACID || fluid == ACID_FLOWING;
    }

    public static BlockState ribState(RibPlan.Part part)
    {
        return switch (part)
        {
            case MOUND -> BREACH_FLESH.defaultBlockState();
            case SINEW -> RIB_SINEW.defaultBlockState();
            case BONE -> RIB_BONE.defaultBlockState();
        };
    }
}
