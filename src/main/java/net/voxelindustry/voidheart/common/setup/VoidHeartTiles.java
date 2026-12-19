package net.voxelindustry.voidheart.common.setup;

import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelTile;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxTile;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleTile;
import net.voxelindustry.voidheart.common.content.shroud.ShroudAltarTile;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryOrbTile;
import net.voxelindustry.voidheart.common.content.mausoleum.SarcophagusTile;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.athanor.AlembicTile;
import net.voxelindustry.voidheart.common.content.athanor.AspectIntakeTile;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.flask.PlacedFlasksTile;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryRiftTile;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.depths.SmokerVentTile;
import net.voxelindustry.voidheart.common.content.door.VoidDoorTile;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.eyebottle.EyeBottleTile;
import net.voxelindustry.voidheart.common.content.heart.VoidHeartTile;
import net.voxelindustry.voidheart.common.content.inventorymover.InventoryInserterTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;
import net.voxelindustry.voidheart.common.content.beholder.BeholderTile;
import net.voxelindustry.voidheart.common.content.permeablebarrier.PermeableBarrierTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.portalinterior.PortalInteriorTile;
import net.voxelindustry.voidheart.common.content.research.CogitantTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnTile;
import net.voxelindustry.voidheart.common.content.research.MeatProxyTile;
import net.voxelindustry.voidheart.common.content.research.VoidLoomTile;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryTile;
import net.voxelindustry.voidheart.common.content.mob.BarnacleNestTile;
import net.voxelindustry.voidheart.common.content.mob.DormantTreantTile;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.content.repair.MendingAltarTile;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterTile;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorTile;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartTiles
{
    public static BlockEntityType<PortalInteriorTile> POCKET_PORTAL;
    public static BlockEntityType<PortalFrameTile> PORTAL_FRAME;
    public static BlockEntityType<PortalFrameCoreTile> PORTAL_FRAME_CORE;
    public static BlockEntityType<VoidAltarTile> VOID_ALTAR;
    public static BlockEntityType<VoidPillarTile> VOID_PILLAR;
    public static BlockEntityType<KnowledgeRepositoryTile> KNOWLEDGE_REPOSITORY;
    public static BlockEntityType<KnowledgeColumnTile>     KNOWLEDGE_COLUMN;
    public static BlockEntityType<CogitantTile>            COGITANT;
    public static BlockEntityType<VoidLoomTile>            VOID_LOOM;
    public static BlockEntityType<MeatProxyTile>           MEAT_PROXY;
    public static BlockEntityType<VoidHeartTile> VOID_HEART;
    public static BlockEntityType<ArmillaryTile> ARMILLARY;
    public static BlockEntityType<ArmillaryRiftTile> ARMILLARY_RIFT;
    public static BlockEntityType<BlessedCradleTile> BLESSED_CRADLE;
    public static BlockEntityType<ShroudAltarTile> SHROUD_ALTAR;
    public static BlockEntityType<DaedalusStrongboxTile> DAEDALUS_STRONGBOX;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.underway.UnderwayCacheTile> UNDERWAY_CACHE;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.underway.UnderwayStashTile> UNDERWAY_STASH;
    public static BlockEntityType<BulkheadLintelTile> BULKHEAD_LINTEL;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.underway.GunlayerRangefinderTile> GUNLAYER_RANGEFINDER;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeTile> CISTERN_INTAKE;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile> SPEAKING_HORN;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerTile> CATALOGUE_DRAWER;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile> ARC_COLLAR;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile> ROLLING_STACKS;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile> SWINGING_FLIGHT;
    public static BlockEntityType<FuneraryOrbTile> FUNERARY_ORB;
    public static BlockEntityType<SarcophagusTile> SARCOPHAGUS;
    public static BlockEntityType<VoidDoorTile> VOID_DOOR;

    public static BlockEntityType<PermeableBarrierTile> PERMEABLE_BARRIER;
    public static BlockEntityType<OculusTableTile>      OCULUS_TABLE;
    public static BlockEntityType<BeholderTile>         BEHOLDER;

    public static BlockEntityType<ExperienceSkullTile> EXPERIENCE_SKULL;
    public static BlockEntityType<BarnacleNestTile> BARNACLE_NEST;
    public static BlockEntityType<DormantTreantTile> DORMANT_TREANT;
    public static BlockEntityType<MendingAltarTile> MENDING_ALTAR;
    public static BlockEntityType<WroughtAnchorTile> WROUGHT_ANCHOR;

    public static BlockEntityType<InventoryInserterTile> INVENTORY_INSERTER;

    public static BlockEntityType<EyeBottleTile> EYE_BOTTLE;
    public static BlockEntityType<ShatterForgeTile> SHATTER_FORGE;

    public static BlockEntityType<RavenousCollectorTile> RAVENOUS_COLLECTOR;
    public static BlockEntityType<RavenousStorageTile> RAVENOUS_STORAGE;
    public static BlockEntityType<RavenousStorageMatrixTile> RAVENOUS_STORAGE_MATRIX;
    public static BlockEntityType<GreatRavenousStorageTile> GREAT_RAVENOUS_STORAGE;
    public static BlockEntityType<RavenousRelayTile> RAVENOUS_RELAY;

    public static BlockEntityType<MalignantTormenterTile> MALIGNANT_TORMENTER;

    public static BlockEntityType<SmokerVentTile> SMOKER_VENT;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.glassed.SandfallSourceTile> SANDFALL_SOURCE;
    public static BlockEntityType<net.voxelindustry.voidheart.common.content.glassed.CrabMoundTile> CRAB_MOUND;

    public static BlockEntityType<AthanorTile> ATHANOR;
    public static BlockEntityType<CrucibleTile> CRUCIBLE;
    public static BlockEntityType<AspectIntakeTile> ASPECT_INTAKE;
    public static BlockEntityType<AlembicTile> ALEMBIC;
    public static BlockEntityType<PlacedFlasksTile> PLACED_FLASKS;

    public static void registerTiles()
    {
        registerTile(ATHANOR = FabricBlockEntityTypeBuilder.create(AthanorTile::new, VoidHeartBlocks.ATHANOR).build(), "athanor");
        registerTile(CRUCIBLE = FabricBlockEntityTypeBuilder.create(CrucibleTile::new, VoidHeartBlocks.CRUCIBLE).build(), "crucible");
        registerTile(ASPECT_INTAKE = FabricBlockEntityTypeBuilder.create(AspectIntakeTile::new, VoidHeartBlocks.ASPECT_INTAKE).build(), "aspect_intake");
        registerTile(ALEMBIC = FabricBlockEntityTypeBuilder.create(AlembicTile::new, VoidHeartBlocks.ALEMBIC).build(), "alembic");
        registerTile(PLACED_FLASKS = FabricBlockEntityTypeBuilder.create(PlacedFlasksTile::new, VoidHeartBlocks.PLACED_FLASKS).build(), "placed_flasks");

        registerTile(SMOKER_VENT = FabricBlockEntityTypeBuilder.create(SmokerVentTile::new, VoidHeartBlocks.SMOKER_VENT).build(), "smoker_vent");
        registerTile(SANDFALL_SOURCE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.glassed.SandfallSourceTile::new, VoidHeartBlocks.SANDFALL_SOURCE).build(), "sandfall_source");
        registerTile(CRAB_MOUND = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.glassed.CrabMoundTile::new, VoidHeartBlocks.CRAB_MOUND).build(), "crab_mound");

        registerTile(POCKET_PORTAL =
                        FabricBlockEntityTypeBuilder.create(PortalInteriorTile::new, VoidHeartBlocks.PORTAL_INTERIOR).build(),
                "pocket_portal");

        registerTile(PORTAL_FRAME =
                        FabricBlockEntityTypeBuilder.create(PortalFrameTile::new, VoidHeartBlocks.PORTAL_FRAME).build(),
                "portal_frame");
        registerTile(PORTAL_FRAME_CORE =
                        FabricBlockEntityTypeBuilder.create(PortalFrameCoreTile::new, VoidHeartBlocks.PORTAL_FRAME_CORE).build(),
                "portal_frame_core");

        registerTile(ARMILLARY =
                        FabricBlockEntityTypeBuilder.create(ArmillaryTile::new, VoidHeartBlocks.ARMILLARY_CORE).build(),
                "armillary");
        registerTile(ARMILLARY_RIFT =
                        FabricBlockEntityTypeBuilder.create(ArmillaryRiftTile::new, VoidHeartBlocks.ARMILLARY_RIFT).build(),
                "armillary_rift");
        registerTile(BLESSED_CRADLE =
                        FabricBlockEntityTypeBuilder.create(BlessedCradleTile::new, VoidHeartBlocks.BLESSED_CRADLE).build(),
                "blessed_cradle");
        registerTile(SHROUD_ALTAR =
                        FabricBlockEntityTypeBuilder.create(ShroudAltarTile::new, VoidHeartBlocks.SHROUD_ALTAR).build(),
                "shroud_altar");
        registerTile(FUNERARY_ORB =
                        FabricBlockEntityTypeBuilder.create(FuneraryOrbTile::new, VoidHeartBlocks.FUNERARY_ORB).build(),
                "funerary_orb");
        registerTile(SARCOPHAGUS =
                        FabricBlockEntityTypeBuilder.create(SarcophagusTile::new, VoidHeartBlocks.SARCOPHAGUS).build(),
                "sarcophagus");

        registerTile(VOID_ALTAR =
                        FabricBlockEntityTypeBuilder.create(VoidAltarTile::new, VoidHeartBlocks.VOID_ALTAR).build(),
                "void_altar");

        registerTile(VOID_PILLAR =
                        FabricBlockEntityTypeBuilder.create(VoidPillarTile::new, VoidHeartBlocks.VOID_PILLAR).build(),
                "void_pillar");

        registerTile(KNOWLEDGE_REPOSITORY =
                        FabricBlockEntityTypeBuilder.create(KnowledgeRepositoryTile::new, VoidHeartBlocks.KNOWLEDGE_REPOSITORY).build(),
                "knowledge_repository");
        registerTile(KNOWLEDGE_COLUMN =
                        FabricBlockEntityTypeBuilder.create(KnowledgeColumnTile::new, VoidHeartBlocks.KNOWLEDGE_COLUMN).build(),
                "knowledge_column");
        registerTile(COGITANT = FabricBlockEntityTypeBuilder.create(CogitantTile::new, VoidHeartBlocks.COGITANT).build(), "cogitant");
        registerTile(VOID_LOOM = FabricBlockEntityTypeBuilder.create(VoidLoomTile::new, VoidHeartBlocks.VOID_LOOM).build(), "void_loom");
        registerTile(MEAT_PROXY = FabricBlockEntityTypeBuilder.create(MeatProxyTile::new, VoidHeartBlocks.MEAT_PROXY).build(), "meat_proxy");

        registerTile(VOID_HEART =
                        FabricBlockEntityTypeBuilder.create(VoidHeartTile::new, VoidHeartBlocks.VOID_HEART).build(),
                "void_heart");

        registerTile(VOID_DOOR =
                        FabricBlockEntityTypeBuilder.create(VoidDoorTile::new, VoidHeartBlocks.VOID_DOOR).build(),
                "void_door");

        registerTile(PERMEABLE_BARRIER =
                        FabricBlockEntityTypeBuilder.create(PermeableBarrierTile::new, VoidHeartBlocks.PERMEABLE_BARRIER).build(),
                "permeable_barrier");

        registerTile(OCULUS_TABLE =
                        FabricBlockEntityTypeBuilder.create(OculusTableTile::new, VoidHeartBlocks.OCULUS_TABLE).build(),
                "oculus_table");

        registerTile(BEHOLDER =
                        FabricBlockEntityTypeBuilder.create(BeholderTile::new, VoidHeartBlocks.BEHOLDER).build(),
                "beholder");

        registerTile(EXPERIENCE_SKULL =
                        FabricBlockEntityTypeBuilder.create(ExperienceSkullTile::new, VoidHeartBlocks.EXPERIENCE_SKULL).build(),
                "experience_skull");
        registerTile(MENDING_ALTAR =
                        FabricBlockEntityTypeBuilder.create(MendingAltarTile::new, VoidHeartBlocks.MENDING_ALTAR).build(),
                "mending_altar");
        registerTile(WROUGHT_ANCHOR =
                        FabricBlockEntityTypeBuilder.create(WroughtAnchorTile::new, VoidHeartBlocks.WROUGHT_ANCHOR).build(),
                "wrought_anchor");

        registerTile(INVENTORY_INSERTER =
                        FabricBlockEntityTypeBuilder.create(InventoryInserterTile::new, VoidHeartBlocks.INVENTORY_INSERTER).build(),
                "inventory_inserter");

        registerTile(EYE_BOTTLE =
                        FabricBlockEntityTypeBuilder.create(EyeBottleTile::new, VoidHeartBlocks.EYE_BOTTLE).build(),
                "eye_bottle");

        registerTile(SHATTER_FORGE = FabricBlockEntityTypeBuilder.create(ShatterForgeTile::new,
                VoidHeartBlocks.OLD_SHATTER_FORGE, VoidHeartBlocks.SHATTER_FORGE, VoidHeartBlocks.STELLAR_SHATTER_FORGE).build(),
                "shatter_forge");

        registerTile(RAVENOUS_COLLECTOR = FabricBlockEntityTypeBuilder.create(RavenousCollectorTile::new, VoidHeartBlocks.RAVENOUS_COLLECTOR).build(),
                "ravenous_collector");
        registerTile(RAVENOUS_STORAGE = FabricBlockEntityTypeBuilder.create(RavenousStorageTile::new, VoidHeartBlocks.RAVENOUS_STORAGE).build(),
                "ravenous_storage");
        registerTile(RAVENOUS_STORAGE_MATRIX = FabricBlockEntityTypeBuilder.create(RavenousStorageMatrixTile::new, VoidHeartBlocks.RAVENOUS_STORAGE_MATRIX).build(),
                "ravenous_storage_matrix");
        registerTile(GREAT_RAVENOUS_STORAGE = FabricBlockEntityTypeBuilder.create(GreatRavenousStorageTile::new, VoidHeartBlocks.GREAT_RAVENOUS_STORAGE).build(),
                "great_ravenous_storage");
        registerTile(RAVENOUS_RELAY = FabricBlockEntityTypeBuilder.create(RavenousRelayTile::new, VoidHeartBlocks.RAVENOUS_RELAY).build(),
                "ravenous_relay");
        registerTile(MALIGNANT_TORMENTER = FabricBlockEntityTypeBuilder.create(MalignantTormenterTile::new, VoidHeartBlocks.MALIGNANT_TORMENTER).build(),
                "malignant_tormenter");
        registerTile(BARNACLE_NEST = FabricBlockEntityTypeBuilder.create(BarnacleNestTile::new, VoidHeartBlocks.BARNACLE_NEST).build(),
                "barnacle_nest");
        registerTile(DORMANT_TREANT = FabricBlockEntityTypeBuilder.create(DormantTreantTile::new, VoidHeartBlocks.DORMANT_TREANT).build(),
                "dormant_treant");
        registerTile(DAEDALUS_STRONGBOX = FabricBlockEntityTypeBuilder.create(DaedalusStrongboxTile::new, VoidHeartBlocks.DAEDALUS_STRONGBOX).build(),
                "daedalus_strongbox");
        registerTile(UNDERWAY_CACHE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.underway.UnderwayCacheTile::new,
                VoidHeartBlocks.UNDERWAY_LOCKER, VoidHeartBlocks.UNDERWAY_CRATE).build(), "underway_cache");
        registerTile(UNDERWAY_STASH = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.underway.UnderwayStashTile::new,
                java.util.Arrays.stream(net.voxelindustry.voidheart.common.world.underway.UnderwayProp.values())
                        .filter(prop -> net.voxelindustry.voidheart.common.content.underway.UnderwayStash.of(prop) != null)
                        .map(VoidHeartBlocks::underwayProp).toArray(net.minecraft.world.level.block.Block[]::new)).build(), "underway_stash");
        registerTile(GUNLAYER_RANGEFINDER = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.underway.GunlayerRangefinderTile::new,
                VoidHeartBlocks.GUNLAYER_RANGEFINDER).build(), "gunlayer_rangefinder");
        registerTile(BULKHEAD_LINTEL = FabricBlockEntityTypeBuilder.create(BulkheadLintelTile::new, VoidHeartBlocks.BULKHEAD_LINTEL).build(),
                "bulkhead_lintel");
        registerTile(CISTERN_INTAKE = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeTile::new, VoidHeartBlocks.CISTERN_INTAKE).build(),
                "cistern_intake");
        registerTile(SPEAKING_HORN = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile::new, VoidHeartBlocks.SPEAKING_HORN).build(),
                "speaking_horn");
        registerTile(CATALOGUE_DRAWER = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerTile::new, VoidHeartBlocks.CATALOGUE_DRAWER).build(),
                "catalogue_drawer");
        registerTile(ARC_COLLAR = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile::new, VoidHeartBlocks.ARC_COLLAR).build(),
                "arc_collar");
        registerTile(ROLLING_STACKS = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile::new, VoidHeartBlocks.STACK_RAIL).build(),
                "rolling_stacks");
        registerTile(SWINGING_FLIGHT = FabricBlockEntityTypeBuilder.create(net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile::new, VoidHeartBlocks.FLIGHT_TURNTABLE).build(),
                "swinging_flight");
    }

    public static void registerTile(BlockEntityType<?> type, String name)
    {
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name), type);
    }
}
