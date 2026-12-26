package net.voxelindustry.voidheart.common.setup;

import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.pathfinder.PathType;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleBlock;
import net.voxelindustry.voidheart.common.content.shroud.InkStainBlock;
import net.voxelindustry.voidheart.common.content.shroud.ShroudAltarBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadPlateBlock;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryOrbBlock;
import net.voxelindustry.voidheart.common.content.mausoleum.SarcophagusBlock;
import net.voxelindustry.voidheart.common.content.salt.SaltWardBlock;
import net.voxelindustry.voidheart.common.content.mob.VoidSkeletonHeadBlock;
import net.voxelindustry.voidheart.common.content.athanor.AlembicBlock;
import net.voxelindustry.voidheart.common.content.athanor.AspectIntakeBlock;
import net.voxelindustry.voidheart.common.content.athanor.AthanorBlock;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleBlock;
import net.voxelindustry.voidheart.common.content.mob.BarnacleNestBlock;
import net.voxelindustry.voidheart.common.content.mob.DormantTreantBlock;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.component.DataComponents;
import net.fabricmc.fabric.impl.datagen.FabricDataGenHelper;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.research.CogitantTile;
import net.voxelindustry.voidheart.common.content.research.MeatProxyBlock;
import net.voxelindustry.voidheart.common.content.research.MeatProxyBlockItem;
import net.voxelindustry.voidheart.common.content.research.RepositoryUpgradeBlock;
import net.voxelindustry.voidheart.common.content.research.VoidLoomBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorBlock;
import net.voxelindustry.voidheart.common.ley.anchor.WroughtAnchorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchorBlock;
import net.voxelindustry.voidheart.common.block.VoidLampBlock;
import net.voxelindustry.voidheart.common.block.VoidMonolithBlock;
import net.voxelindustry.voidheart.common.item.LoreBlockItem;
import net.voxelindustry.voidheart.common.content.flask.PlacedFlasksBlock;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarBlock;
import net.voxelindustry.voidheart.common.content.beam.BeamFocusBlock;
import net.voxelindustry.voidheart.common.content.depths.AttachedGrowthBlock;
import net.voxelindustry.voidheart.common.content.depths.SmokerVentBlock;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundBlock;
import net.voxelindustry.voidheart.common.content.glassed.FusedGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.SandfallSourceBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedSandstoneBlock;
import net.voxelindustry.voidheart.common.content.glassed.SinkingSandBlock;
import net.voxelindustry.voidheart.common.content.depths.StrandPlantBlock;
import net.voxelindustry.voidheart.common.content.depths.TubeWormsBlock;
import net.voxelindustry.voidheart.common.content.door.RiftEntryBlock;
import net.voxelindustry.voidheart.common.content.door.VoidDoorBlock;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageBlock;
import net.voxelindustry.voidheart.common.content.essence.GreatRavenousStorageTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageBlockItem;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageItemBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlock;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageMatrixBlockItem;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.eyebottle.EyeBottleBlock;
import net.voxelindustry.voidheart.common.content.heart.VoidHeartBlock;
import net.voxelindustry.voidheart.common.content.inventorymover.InventoryInserterBlock;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableBlock;
import net.voxelindustry.voidheart.common.content.beholder.BeholderBlock;
import net.voxelindustry.voidheart.common.content.permeablebarrier.PermeableBarrierBlock;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.research.KnowledgeRepositoryBlock;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameBlock;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreBlock;
import net.voxelindustry.voidheart.common.content.portalframe.VoidStoneBricksBlock;
import net.voxelindustry.voidheart.common.content.portalinterior.PortalInteriorBlock;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullBlock;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullItemBlock;
import net.voxelindustry.voidheart.common.content.repair.MendingAltarBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryBaseBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryCoreBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryHubBlock;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryRiftBlock;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeTier;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeBlock;
import net.voxelindustry.voidheart.common.content.shatterforge.VoidConduitBlock;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterBlock;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterBlockItem;
import net.voxelindustry.voidheart.common.content.tormenter.MalignantTormenterPartBlock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusPropBlock;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCabinetBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayEmbrasureBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayShutterBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMosaicBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayHatchBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.CookOff;
import net.voxelindustry.voidheart.common.content.underway.UnderwayTrackBlock;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartBlocks
{
    private static final int RIFT_LIGHT = 10;

    public static Block PORTAL_INTERIOR;
    public static Block PORTAL_FRAME;
    public static Block PORTAL_FRAME_CORE;

    public static Block POCKET_WALL;
    public static Block BARNACLE_NEST;
    public static Block DORMANT_TREANT;
    public static Block VOID_SKELETON_HEAD;
    public static Block MARIONETTE_SOLDIER_HEAD;
    public static Block MARIONETTE_DANCER_HEAD;
    public static Block MARIONETTE_JESTER_HEAD;
    public static Block VOIDSTONE;
    public static Block VOIDSTONE_STAIRS;
    public static Block VOIDSTONE_SLAB;
    public static Block VOIDSTONE_WALL;
    public static Block VOIDSTONE_CHISELED;

    public static Block VOIDSTONE_POLISHED;
    public static Block VOIDSTONE_POLISHED_STAIRS;
    public static Block VOIDSTONE_POLISHED_SLAB;
    public static Block VOIDSTONE_POLISHED_WALL;

    public static Block VOIDSTONE_BRICKS;
    public static Block VOIDSTONE_BRICKS_STAIRS;
    public static Block VOIDSTONE_BRICKS_SLAB;
    public static Block VOIDSTONE_BRICKS_WALL;

    public static Block VOIDSTONE_BRICKS_VERTICAL;

    public static Block VOIDSTONE_BRICKS_CRACKED;
    public static Block VOIDSTONE_BRICKS_CRACKED_STAIRS;
    public static Block VOIDSTONE_BRICKS_CRACKED_SLAB;
    public static Block VOIDSTONE_BRICKS_CRACKED_WALL;

    public static Block VOIDSTONE_TILE;
    public static Block VOIDSTONE_TILE_SMALL;
    public static Block VOIDSTONE_TILE_SMALL_STAIRS;
    public static Block VOIDSTONE_TILE_SMALL_SLAB;
    public static Block VOIDSTONE_TILE_SMALL_WALL;

    public static Block VOIDSTONE_TILE_SMALL_CARVED;
    public static Block VOIDSTONE_TILE_SMALL_CHISELED;
    public static Block ELDRITCH_VOIDSTONE;
    public static Block VOIDSTONE_WRITHING;
    public static Block VILE_FLESH;
    public static Block VILE_FLESH_BRUISED;
    public static Block BLESSED_CRADLE;
    public static Block SHROUD_FRAME;
    public static Block SHROUD_SEAL;
    public static Block SHROUD_ALTAR;
    public static Block INK_STAIN_FAINT;
    public static Block INK_STAIN;
    public static Block INK_STAIN_POOLED;
    public static Block DAEDALUS_STRONGBOX;
    public static Block BULKHEAD_LINTEL;
    public static Block BULKHEAD_PLATE;
    public static Block CISTERN_INTAKE;
    public static Block SPEAKING_HORN;
    public static Block ARC_COLLAR;
    public static Block STACK_RAIL;
    public static Block STACK_END;
    public static Block FLIGHT_TURNTABLE;
    public static Block INGROWN_RIDGE;
    public static Block INGROWN_KNOT;
    public static Block CONDUCTOR_COIL;
    public static Block CRIER_BELL;
    public static Block DIVER_HELMET;
    public static Block CATALOGUE_DRAWER;
    public static Block REGISTRAR_LEDGER;
    public static Block PENDULUM_EYE;
    public static Block STOKER_WHISTLE;
    public static Block MARSHAL_LAMP;
    public static Block GUNLAYER_RANGEFINDER;
    public static Block FUNERARY_ORB;
    public static Block SARCOPHAGUS;
    public static Block VOIDSTONE_GLYPHS;
    public static Block VOIDSTONE_STARRED;
    public static Block VOIDSTONE_WRITHING_BLOSSOM;
    public static Block VOIDSTONE_WRITHING_MAW;
    public static Block VOIDSTONE_PILLAR;
    public static Block VOIDSTONE_PILLAR_SLAB;
    public static Block VOIDSTONE_PILLAR_STAIRS;
    public static Block VOIDSTONE_WEATHERED_PILLAR;

    public static Block BRONZE_INLAID_VOIDSTONE;
    public static Block IRON_INLAID_VOIDSTONE;
    public static Block VOIDSTONE_ENGRAVED_GEAR;
    public static Block VOIDSTONE_ENGRAVED_EYE;
    public static Block CAGED_LAMP_AMBER;
    public static Block CAGED_LAMP_TEAL;
    public static Block CAGED_LAMP_PALE;
    public static Block UMBRAL_RUG;
    public static Block VIOLET_RUG;
    public static Block TEAL_RUG;
    public static Block VOIDSTONE_BOOKSHELF;
    public static Block RUINED_VOIDSTONE_BOOKSHELF;

    public static Block VOID_LAMP;

    public static Block VOID_ALTAR;
    public static Block VOID_PILLAR;
    public static Block KNOWLEDGE_REPOSITORY;
    public static Block KNOWLEDGE_COLUMN;
    public static Block COGITANT;
    public static Block VOID_LOOM;
    public static Block MEAT_PROXY;

    public static Block VOID_HEART;

    public static Block VOID_MONOLITH;
    public static Block VOID_MONOLITH_CAP;

    public static Block VOID_DOOR;
    public static Block RIFT_ENTRY;
    public static Block OLD_ANCHOR;
    public static Block WROUGHT_ANCHOR;
    public static Block PERMEABLE_BARRIER;
    public static Block OCULUS_TABLE;
    public static Block BEHOLDER;

    public static Block EXPERIENCE_SKULL;
    public static Block MENDING_ALTAR;

    public static Block INVENTORY_INSERTER;

    public static Block EYE_BOTTLE;

    /**
     * The forge on conduit columns, any number of ingredients and an overclock.
     */
    public static Block SHATTER_FORGE;
    /**
     * Forges raised before the rework keep their id and their old frame, and craft into the new one.
     */
    public static Block OLD_SHATTER_FORGE;
    public static Block STELLAR_SHATTER_FORGE;

    public static Block ATHANOR;
    public static Block ALEMBIC;
    public static Block CRUCIBLE;
    public static Block ASPECT_INTAKE;
    public static Block SALT_WARD;
    public static Block PLACED_FLASKS;
    public static Block ARMILLARY_CORE;
    public static Block ARMILLARY_BASE_SIDE;
    public static Block ARMILLARY_BASE_CORNER;
    public static Block ARMILLARY_HUB;
    public static Block ARMILLARY_RIFT;
    public static Block VOID_CONDUIT;
    public static Block BEAM_FOCUS;

    public static Block MALIGNANT_TORMENTER;
    public static Block MALIGNANT_TORMENTER_PART;

    public static Block SMALL_AZURIUM_BUNDLE;
    public static Block MEDIUM_AZURIUM_BUNDLE;
    public static Block LARGE_AZURIUM_BUNDLE;
    public static Block SMALL_RUBRUM_BUNDLE;
    public static Block MEDIUM_RUBRUM_BUNDLE;
    public static Block LARGE_RUBRUM_BUNDLE;
    public static Block SMALL_MEMORIAM_BUNDLE;
    public static Block MEDIUM_MEMORIAM_BUNDLE;
    public static Block LARGE_MEMORIAM_BUNDLE;

    public static Block ARROGANT_IRON_BLOCK;
    public static Block CUT_ARROGANT_IRON;
    public static Block CUT_ARROGANT_IRON_STAIRS;
    public static Block CUT_ARROGANT_IRON_SLAB;
    public static Block CUT_ARROGANT_IRON_WALL;

    public static Block RAVENOUS_GOLD_BLOCK;
    public static Block CUT_RAVENOUS_GOLD;
    public static Block CUT_RAVENOUS_GOLD_STAIRS;
    public static Block CUT_RAVENOUS_GOLD_SLAB;
    public static Block CUT_RAVENOUS_GOLD_WALL;

    public static Block SEETHING_STEEL_BLOCK;
    public static Block CUT_SEETHING_STEEL;
    public static Block CUT_SEETHING_STEEL_STAIRS;
    public static Block CUT_SEETHING_STEEL_SLAB;
    public static Block CUT_SEETHING_STEEL_WALL;
    public static Block ARROGANT_IRON_ANVIL;
    public static Block CHIPPED_ARROGANT_IRON_ANVIL;
    public static Block DAMAGED_ARROGANT_IRON_ANVIL;
    public static Block SEETHING_STEEL_ANVIL;
    public static Block CHIPPED_SEETHING_STEEL_ANVIL;
    public static Block DAMAGED_SEETHING_STEEL_ANVIL;

    public static Block COVETOUS_COPPER_BLOCK;
    public static Block CUT_COVETOUS_COPPER;
    public static Block CUT_COVETOUS_COPPER_STAIRS;
    public static Block CUT_COVETOUS_COPPER_SLAB;
    public static Block CUT_COVETOUS_COPPER_WALL;

    public static Block LISTLESS_LEAD_BLOCK;
    public static Block CUT_LISTLESS_LEAD;
    public static Block CUT_LISTLESS_LEAD_STAIRS;
    public static Block CUT_LISTLESS_LEAD_SLAB;
    public static Block CUT_LISTLESS_LEAD_WALL;

    public static Block RAVENOUS_COLLECTOR;
    public static Block RAVENOUS_STORAGE;
    public static Block RAVENOUS_STORAGE_MATRIX;
    public static Block GREAT_RAVENOUS_STORAGE;
    public static Block RAVENOUS_RELAY;

    public static Block ABYSSAL_ROCK;
    public static Block ABYSSAL_ROCK_STAIRS;
    public static Block ABYSSAL_ROCK_SLAB;
    public static Block ABYSSAL_ROCK_WALL;
    public static Block ABYSSAL_SILT;
    public static Block SULFIDE_CRUST;
    /** Overworld ground at the foot of a ley menhir, seared by the current running under it. */
    public static Block LEY_SEARED_SOIL;
    public static Block LEY_SEARED_STONE;
    public static Block LEY_VEINED_STONE;
    public static Block LEY_SEARED_SAND;
    public static Block LEY_MENHIR;
    public static Block SMOKER_VENT;

    // Glassed Wastes
    public static Block SUN_SANDSTONE;
    public static Block SUN_SANDSTONE_STAIRS;
    public static Block SUN_SANDSTONE_SLAB;
    public static Block SUN_SANDSTONE_WALL;
    public static Block SUN_SANDSTONE_BRICKS;
    public static Block SUN_SANDSTONE_BRICK_STAIRS;
    public static Block SUN_SANDSTONE_BRICK_SLAB;
    public static Block SUN_SANDSTONE_BRICK_WALL;
    public static Block CUT_SUN_SANDSTONE;
    public static Block CARVED_SUN_SANDSTONE;
    /** Sun sandstone whose top the flash ran to glass. */
    public static Block GLASSED_SANDSTONE;
    public static Block TURQUOISE_TILE;
    public static Block LAPIS_TILE;
    public static Block FUSED_GLASS;
    public static Block BRITTLE_GLASS;
    public static Block SHADOWED_GLASS;
    public static Block SHADOWED_SANDSTONE;
    public static Block VOID_SAND;
    public static Block SINKING_SAND;
    public static Block SANDFALL_SOURCE;
    public static Block CRAB_MOUND;
    public static Block PALLID_CORAL_BLOCK;
    public static Block VIOLET_CORAL_BLOCK;
    public static Block LUMEN_CORAL_BLOCK;
    public static Block PALLID_CORAL;
    public static Block VIOLET_CORAL;
    public static Block LUMEN_CORAL;
    public static Block STILL_KELP;
    public static Block DRIFT_ALGAE;
    public static Block GLOW_ALGAE;
    public static Block GIANT_TUBE_WORMS;
    public static Block STILL_ANEMONE;
    public static Block BARNACLE_CRUST;

    private static final Map<DaedalusProp, Block> DAEDALUS_PROPS = new EnumMap<>(DaedalusProp.class);
    private static final Map<UnderwayProp, Block> UNDERWAY_PROPS = new EnumMap<>(UnderwayProp.class);
    public static Block UNDERWAY_CONCRETE;
    public static Block UNDERWAY_STAINED_CONCRETE;
    public static Block UNDERWAY_ARMOUR;
    public static Block UNDERWAY_FORMED_CONCRETE;
    public static Block UNDERWAY_CRACKED_CONCRETE;
    public static Block UNDERWAY_HAZARD_ARMOUR;
    public static Block UNDERWAY_BLAST_GATE;
    public static Block UNDERWAY_HATCH;
    public static Block UNDERWAY_EMBRASURE;
    public static Block UNDERWAY_SHUTTER;
    public static Block UNDERWAY_MOSAIC;
    public static Block UNDERWAY_MOSAIC_BED;
    public static Block UNDERWAY_GRATING;
    public static Block UNDERWAY_STEEL_STAIRS;
    public static Block UNDERWAY_TRUNK_RAIL;
    public static Block UNDERWAY_TRACK_TIE;
    public static Block UNDERWAY_FEEDER_RAIL;
    public static Block UNDERWAY_BALLAST;
    public static Block UNDERWAY_RUBBLE;
    public static Block UNDERWAY_DOOR;
    public static Block UNDERWAY_LOCKER;
    public static Block UNDERWAY_SURGE_DOOR;
    public static Block UNDERWAY_CRATE;

    public static Block ATELIER_ASHLAR;
    public static Block ATELIER_FLAGS;
    public static Block ATELIER_PLATE;
    public static Block ATELIER_STAR_FLOOR;
    public static Block ATELIER_STEAM_BED;
    public static Block ATELIER_PANEL;
    public static Block ATELIER_PIER;
    public static Block ATELIER_BRASS;
    public static Block ATELIER_COFFER;
    public static Block ATELIER_CORNICE;
    public static Block ATELIER_GRILLE;
    public static Block ATELIER_RAILING;
    public static Block ATELIER_STAIRS;
    public static Block ATELIER_PLINTH;

    public static final List<Block> MINEABLE_BLOCKS = new ArrayList<>();

    public static void registerBlocks()
    {
        PORTAL_INTERIOR = registerBlock("portal_interior", PortalInteriorBlock::new, BlockBehaviour.Properties.of(), false);
        PORTAL_FRAME = registerBlock("portal_frame", PortalFrameBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(4F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE), false);
        PORTAL_FRAME_CORE = registerBlock("portal_frame_core", PortalFrameCoreBlock::new, BlockBehaviour.Properties.of(), false);

        VOID_ALTAR = registerBlock("void_altar", VoidAltarBlock::new, BlockBehaviour.Properties.of(), true);
        VOID_PILLAR = registerBlock("void_pillar", VoidPillarBlock::new, BlockBehaviour.Properties.of(), true);
        KNOWLEDGE_REPOSITORY = registerBlock("knowledge_repository", KnowledgeRepositoryBlock::new, BlockBehaviour.Properties.of(), false);
        KNOWLEDGE_COLUMN = registerBlock("knowledge_column", KnowledgeColumnBlock::new, BlockBehaviour.Properties.of(), true);
        COGITANT = registerBlock("cogitant", properties -> new RepositoryUpgradeBlock<>(properties, Block.box(2, 0, 2, 14, 13, 14),
                () -> VoidHeartTiles.COGITANT, CogitantTile::new, CogitantTile::clientTick), BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .sound(SoundType.STONE), true);
        VOID_LOOM = registerBlock("void_loom", VoidLoomBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .sound(SoundType.STONE), true);
        MEAT_PROXY = registerBlock("meat_proxy", properties -> new MeatProxyBlock(properties, Block.box(1, 0, 1, 15, 15, 15)), BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .strength(1F)
                .noOcclusion()
                .sound(SoundType.SLIME_BLOCK), MeatProxyBlockItem::new);

        VOID_HEART = registerBlock("void_heart_block", VoidHeartBlock::new, BlockBehaviour.Properties.of(), false);

        POCKET_WALL = registerBlock("pocket_wall", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .strength(-1.0F, 3600000.0F)
                        .noLootTable()
                        .isValidSpawn((state, world, pos, type) -> false), false);

        VOIDSTONE = registerBlock("voidstone", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(2F, 6.0F), true);

        VOIDSTONE_POLISHED = registerBlock("voidstone_polished", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        VOIDSTONE_BRICKS = registerBlock("voidstone_bricks", VoidStoneBricksBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_BRICKS_CRACKED = registerBlock("voidstone_bricks_cracked", VoidStoneBricksBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_CHISELED = registerBlock("voidstone_chiseled", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        VOIDSTONE_BRICKS_VERTICAL = registerBlock("voidstone_bricks_vertical", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        VOIDSTONE_TILE = registerBlock("voidstone_tile", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_TILE_SMALL = registerBlock("voidstone_tile_small", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_TILE_SMALL_CARVED = registerBlock("voidstone_tile_small_carved", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_TILE_SMALL_CHISELED = registerBlock("voidstone_tile_small_chiseled", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        ELDRITCH_VOIDSTONE = registerBlock("eldritch_voidstone", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        BLESSED_CRADLE = registerBlock("blessed_cradle", BlessedCradleBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .sound(SoundType.DEEPSLATE_BRICKS)
                        .strength(-1.0F, 3600000.0F)
                        .noLootTable()
                        .noOcclusion(), true);
        // A shroud gate in the Daedalus, whose walls can be mined without end, is kept whole: nothing of it can be broken
        SHROUD_FRAME = registerBlock("shroud_frame", RotatedPillarBlock::new, shroudStone(), true);
        SHROUD_SEAL = registerBlock("shroud_seal", Block::new, shroudStone(), true);
        SHROUD_ALTAR = registerBlock("shroud_altar", ShroudAltarBlock::new, shroudStone().noOcclusion(), true);
        INK_STAIN_FAINT = registerInkStain("ink_stain_faint");
        INK_STAIN = registerInkStain("ink_stain");
        INK_STAIN_POOLED = registerInkStain("ink_stain_pooled");
        // A garrison's strongbox can't be broken while sealed; once open it breaks to nothing but what it still holds
        DAEDALUS_STRONGBOX = registerBlock("daedalus_strongbox", DaedalusStrongboxBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.COPPER)
                .strength(-1.0F, 3600000.0F)
                .noLootTable(), true);
        // A bulkhead keeps its doorway's clock and can't be broken or moved; only a boulder knocks its plate open for a while
        BULKHEAD_LINTEL = registerBlock("bulkhead_lintel", BulkheadLintelBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.COPPER)
                .strength(-1.0F, 3600000.0F)
                .lightLevel(state -> state.getValue(BulkheadLintelBlock.PHASE).light)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noLootTable(), false);
        BULKHEAD_PLATE = registerBlock("bulkhead_plate", BulkheadPlateBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WARPED_STEM)
                .sound(SoundType.COPPER)
                .strength(-1.0F, 3600000.0F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noLootTable(), false);
        // A cistern's intake breaks like hard stone, but only comes away whole under silk touch
        CISTERN_INTAKE = registerBlock("cistern_intake", net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE_BRICKS)
                .strength(3.5F, 9.0F)
                .lightLevel(net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeBlock::light)
                .isValidSpawn(VoidHeartBlocks::never), true);
        // A warren's horn breaks like its wall, but only comes away whole under silk touch
        SPEAKING_HORN = registerBlock("speaking_horn", net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.DIDGERIDOO)
                .requiresCorrectToolForDrops()
                .sound(SoundType.COPPER)
                .strength(3.0F, 9.0F)
                .lightLevel(net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock::light)
                .isValidSpawn(VoidHeartBlocks::never), true);
        ARC_COLLAR = registerBlock("arc_collar", net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.COPPER)
                .strength(3.0F, 9.0F)
                .lightLevel(net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock::light)
                .isValidSpawn(VoidHeartBlocks::never), true);
        // An archive's stack rails are set into its floor for good, so no bay loses its clock
        STACK_RAIL = registerBlock("stack_rail", net.voxelindustry.voidheart.common.content.daedalus.StackRailBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.DEEPSLATE_TILES)
                .strength(-1.0F, 3600000.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noLootTable(), true);
        // A carriage's end breaks like the shelves it closes, but only comes away whole under silk touch
        STACK_END = registerBlock("stack_end", net.voxelindustry.voidheart.common.content.daedalus.StackEndBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.POLISHED_DEEPSLATE)
                .strength(2.5F, 6.0F)
                .isValidSpawn(VoidHeartBlocks::never), true);
        // A stairwell's turntables are set for good, so no swinging flight loses its clock
        FLIGHT_TURNTABLE = registerBlock("flight_turntable", net.voxelindustry.voidheart.common.content.daedalus.FlightTurntableBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.COPPER)
                .strength(-1.0F, 3600000.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE)
                .noLootTable(), true);
        // Raised by the Ingrown's slam, it crumbles of itself and drops nothing
        INGROWN_RIDGE = registerBlock("ingrown_ridge", net.voxelindustry.voidheart.common.content.daedalus.IngrownRidgeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.STONE)
                .strength(0.8F, 1.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.POPPED)
                .noLootTable(), false);
        INGROWN_KNOT = registerBlock("ingrown_knot", net.voxelindustry.voidheart.common.content.daedalus.IngrownKnotBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".ingrown_knot.lore"));
        CONDUCTOR_COIL = registerBlock("conductor_coil", net.voxelindustry.voidheart.common.content.daedalus.ConductorCoilBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_ORANGE)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.COPPER)
                        .strength(2.0F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".conductor_coil.lore"));
        CRIER_BELL = registerBlock("crier_bell", net.voxelindustry.voidheart.common.content.daedalus.CrierBellBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .strength(2.0F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".crier_bell.lore"));
        DIVER_HELMET = registerBlock("diver_helmet", net.voxelindustry.voidheart.common.content.daedalus.DiverHelmetBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.COPPER)
                        .strength(2.0F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".diver_helmet.lore"));
        REGISTRAR_LEDGER = registerBlock("registrar_ledger", net.voxelindustry.voidheart.common.content.daedalus.RegistrarLedgerBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BROWN)
                        .sound(SoundType.CHISELED_BOOKSHELF)
                        .strength(1.5F, 3.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".registrar_ledger.lore"));
        PENDULUM_EYE = registerBlock("pendulum_eye", net.voxelindustry.voidheart.common.content.daedalus.PendulumEyeBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.CHAIN)
                        .strength(2.0F, 6.0F)
                        .lightLevel(net.voxelindustry.voidheart.common.content.daedalus.PendulumEyeBlock::light)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".pendulum_eye.lore"));
        STOKER_WHISTLE = registerBlock("stoker_whistle", net.voxelindustry.voidheart.common.content.underway.StokerWhistleBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .strength(2.0F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".stoker_whistle.lore"));
        MARSHAL_LAMP = registerBlock("marshal_lamp", net.voxelindustry.voidheart.common.content.underway.MarshalLampBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .strength(2.0F, 6.0F)
                        .lightLevel(state -> state.getValue(net.voxelindustry.voidheart.common.content.underway.MarshalLampBlock.LIT) ? net.voxelindustry.voidheart.common.content.underway.MarshalLampBlock.LIGHT : 0)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".marshal_lamp.lore"));
        GUNLAYER_RANGEFINDER = registerBlock("gunlayer_rangefinder", net.voxelindustry.voidheart.common.content.underway.GunlayerRangefinderBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.GOLD)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.METAL)
                        .strength(2.0F, 6.0F)
                        .noOcclusion(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".gunlayer_rangefinder.lore"));
        // An archive's catalogue drawer breaks like its wall while empty and can't be broken while it holds something; it only comes away whole under silk
        // touch, and no blast shifts it
        CATALOGUE_DRAWER = registerBlock("catalogue_drawer", net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE_BRICKS)
                .strength(3.0F, 3600000.0F)
                .lightLevel(net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock::light)
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn(VoidHeartBlocks::never), true);
        FUNERARY_ORB = registerBlock("funerary_orb", FuneraryOrbBlock::new, shroudStone().noOcclusion().noCollision().lightLevel(state -> 13)
                .sound(SoundType.AMETHYST), true);
        SARCOPHAGUS = registerBlock("sarcophagus", SarcophagusBlock::new, shroudStone().noOcclusion(), false);
        VOIDSTONE_GLYPHS = registerBlock("voidstone_glyphs", Block::new, voidstoneProperties(), true);
        VOIDSTONE_STARRED = registerBlock("voidstone_starred", Block::new, voidstoneProperties(), true);
        VILE_FLESH = registerBlock("vile_flesh", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.CRIMSON_NYLIUM)
                        .sound(SoundType.SCULK)
                        .strength(1.2F, 4.0F), true);
        VILE_FLESH_BRUISED = registerBlock("vile_flesh_bruised", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.TERRACOTTA_PURPLE)
                        .sound(SoundType.SCULK)
                        .strength(1.2F, 4.0F), true);

        VOIDSTONE_WRITHING = registerBlock("voidstone_writhing", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_WRITHING_BLOSSOM = registerBlock("voidstone_writhing_blossom", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_WRITHING_MAW = registerBlock("voidstone_writhing_maw", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        VOIDSTONE_PILLAR = registerBlock("voidstone_pillar", RotatedPillarBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);
        VOIDSTONE_WEATHERED_PILLAR = registerBlock("voidstone_pillar_weathered", RotatedPillarBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .sound(SoundType.STONE)
                        .strength(1.5F, 6.0F), true);

        registerDaedalusDecor();

        VOID_MONOLITH =registerBlock("void_monolith", VoidMonolithBlock::new, BlockBehaviour.Properties.of(), true);
        VOID_MONOLITH_CAP = registerBlock("void_monolith_cap", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_BLACK)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .strength(1.5F, 6.0F)
                        .sound(SoundType.STONE), true);

        VOID_LAMP = registerBlock("void_lamp", VoidLampBlock::new, BlockBehaviour.Properties.of(), true);

        VOID_DOOR = registerBlock("void_door", VoidDoorBlock::new, BlockBehaviour.Properties.of(), true);
        // Raised and collapsed by its Rift Key alone
        RIFT_ENTRY = registerBlock("rift_entry", RiftEntryBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1F, 3600000F)
                .noLootTable()
                .noOcclusion()
                .lightLevel(state -> 5)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.AMETHYST_CLUSTER), false);
        // Always open, so walkers would take it for a doorway and stick on its panel, which stands free of any wall
        LandPathTypeRegistry.register(RIFT_ENTRY, PathType.BLOCKED, null);

        OLD_ANCHOR = registerBlock("old_anchor", OldAnchorBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(-1F, 3600000F)
                .noLootTable()
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), false);
        WROUGHT_ANCHOR = registerBlock("wrought_anchor", WroughtAnchorBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3F, 6F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), WroughtAnchorItem::new);

        PERMEABLE_BARRIER = registerBlock("permeable_barrier", PermeableBarrierBlock::new, BlockBehaviour.Properties.of(), true);

        OCULUS_TABLE = registerBlock("oculus_table", OculusTableBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .lightLevel(state -> 7)
                .sound(SoundType.STONE), true);

        BEHOLDER = registerBlock("beholder", BeholderBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .lightLevel(state -> 5)
                .noOcclusion()
                .sound(SoundType.STONE), true);

        BARNACLE_NEST = registerBlock("barnacle_nest", BarnacleNestBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .requiresCorrectToolForDrops()
                .strength(10, 3)
                .noOcclusion()
                .sound(SoundType.SLIME_BLOCK), true);
        // Passes for a dark oak log in every way a player can tell, short of coming near
        DORMANT_TREANT = registerBlock("dormant_treant", DormantTreantBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .instrument(NoteBlockInstrument.BASS)
                .strength(2)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.WOOD), true);
        VOID_SKELETON_HEAD = registerBlock("void_skeleton_head", VoidSkeletonHeadBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.SKELETON)
                .strength(1)
                .noOcclusion()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.BONE_BLOCK),
                (block, properties) -> new BlockItem(block, properties.component(DataComponents.EQUIPPABLE,
                        Equippable.builder(EquipmentSlot.HEAD).setSwappable(false).build())));
        MARIONETTE_SOLDIER_HEAD = registerPuppetHead("marionette_soldier_head");
        MARIONETTE_DANCER_HEAD = registerPuppetHead("marionette_dancer_head");
        MARIONETTE_JESTER_HEAD = registerPuppetHead("marionette_jester_head");

        EXPERIENCE_SKULL = registerBlock("experience_skull", ExperienceSkullBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE), ExperienceSkullItemBlock::new);
        MENDING_ALTAR = registerBlock("mending_altar", MendingAltarBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE), true);

        INVENTORY_INSERTER = registerBlock("inventory_inserter", InventoryInserterBlock::new, BlockBehaviour.Properties.of(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".inventory_inserter.lore1", MODID + ".inventory_inserter.lore2"));

        EYE_BOTTLE = registerBlock("eye_bottle", EyeBottleBlock::new, BlockBehaviour.Properties.of(),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".eye_bottle.lore"));

        OLD_SHATTER_FORGE = registerBlock("shatter_forge", properties -> new ShatterForgeBlock(properties, ForgeTier.OLD), BlockBehaviour.Properties.of(),
                BlockItem::new, false);
        SHATTER_FORGE = registerBlock("graven_shatter_forge", properties -> new ShatterForgeBlock(properties, ForgeTier.GRAVEN), BlockBehaviour.Properties.of(), true);
        STELLAR_SHATTER_FORGE = registerBlock("stellar_shatter_forge", properties -> new ShatterForgeBlock(properties, ForgeTier.STELLAR), BlockBehaviour.Properties.of(),
                (block, properties) -> new BlockItem(block, properties.rarity(net.minecraft.world.item.Rarity.RARE)), true);
        ARMILLARY_CORE = registerBlock("armillary_core", ArmillaryCoreBlock::new, BlockBehaviour.Properties.of(), true);
        ARMILLARY_HUB = registerArmillaryPart("armillary_hub", ArmillaryHubBlock::new, ArmillaryHubBlock::lightLevel);
        ARMILLARY_RIFT = registerArmillaryPart("armillary_rift", ArmillaryRiftBlock::new, state -> RIFT_LIGHT);
        VOID_CONDUIT = registerBlock("void_conduit", VoidConduitBlock::new, BlockBehaviour.Properties.of(), true);
        BEAM_FOCUS = registerBlock("beam_focus", BeamFocusBlock::new, BlockBehaviour.Properties.of(), true);

        ARROGANT_IRON_BLOCK = registerBlock("arrogant_iron_block", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        CUT_ARROGANT_IRON = registerBlock("cut_arrogant_iron", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_PURPLE)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        RAVENOUS_GOLD_BLOCK = registerBlock("ravenous_gold_block", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_LIGHT_GREEN)
                        .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        CUT_RAVENOUS_GOLD = registerBlock("cut_ravenous_gold", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_LIGHT_GREEN)
                        .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        ARMILLARY_BASE_SIDE = registerArmillaryBase("armillary_base_side", CUT_RAVENOUS_GOLD, false, Shapes.or(
                Block.box(0, 0, 0, 16, 3, 16),
                Block.box(0, 3, 1, 16, 4, 16),
                Block.box(0, 4, 2, 16, 9, 16),
                Block.box(0, 9, 3, 16, 10, 16),
                Block.box(0, 10, 4, 16, 13, 16),
                Block.box(7, 13, 5, 9, 14, 11)));
        ARMILLARY_BASE_CORNER = registerArmillaryBase("armillary_base_corner", VOIDSTONE_CHISELED, true, Shapes.or(
                Block.box(0, 0, 0, 4, 3, 16),
                Block.box(4, 0, 2, 6, 3, 16),
                Block.box(6, 0, 4, 12, 3, 16),
                Block.box(12, 0, 10, 14, 3, 16),
                Block.box(14, 0, 12, 16, 3, 16),
                Block.box(0, 3, 1, 2, 4, 16),
                Block.box(2, 3, 2, 4, 4, 16),
                Block.box(4, 3, 4, 6, 4, 16),
                Block.box(6, 3, 4, 12, 10, 10),
                Block.box(6, 3, 10, 12, 4, 16),
                Block.box(12, 3, 12, 14, 4, 16),
                Block.box(14, 3, 14, 15, 4, 16),
                Block.box(0, 4, 2, 2, 9, 16),
                Block.box(2, 4, 4, 4, 9, 16),
                Block.box(4, 4, 6, 6, 9, 16),
                Block.box(6, 4, 10, 10, 9, 16),
                Block.box(10, 4, 12, 12, 9, 16),
                Block.box(12, 4, 14, 14, 9, 16),
                Block.box(0, 9, 4, 2, 10, 16),
                Block.box(2, 9, 6, 4, 10, 16),
                Block.box(4, 9, 8, 6, 10, 16),
                Block.box(6, 9, 10, 8, 10, 16),
                Block.box(8, 9, 12, 10, 10, 16),
                Block.box(10, 9, 14, 12, 10, 16),
                Block.box(7, 10, 5, 11, 16, 9),
                Block.box(0, 10, 6, 2, 13, 16),
                Block.box(2, 10, 8, 4, 13, 16),
                Block.box(4, 10, 10, 6, 13, 16),
                Block.box(6, 10, 12, 8, 13, 16),
                Block.box(8, 10, 14, 10, 13, 16),
                Block.box(7, 16, 5, 11, 17, 9),
                Block.box(6, 17, 6, 10, 20, 10)));
        SEETHING_STEEL_BLOCK = registerBlock("seething_steel_block", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_RED)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .lightLevel(state -> 4)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        CUT_SEETHING_STEEL = registerBlock("cut_seething_steel", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_RED)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .lightLevel(state -> 4)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        DAMAGED_ARROGANT_IRON_ANVIL = registerSinAnvil("damaged_arrogant_iron_anvil", MapColor.COLOR_PURPLE, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.ARROGANT_IRON_RESILIENCE, 0, null);
        CHIPPED_ARROGANT_IRON_ANVIL = registerSinAnvil("chipped_arrogant_iron_anvil", MapColor.COLOR_PURPLE, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.ARROGANT_IRON_RESILIENCE, 0, DAMAGED_ARROGANT_IRON_ANVIL);
        ARROGANT_IRON_ANVIL = registerSinAnvil("arrogant_iron_anvil", MapColor.COLOR_PURPLE, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.ARROGANT_IRON_RESILIENCE, 0, CHIPPED_ARROGANT_IRON_ANVIL);
        DAMAGED_SEETHING_STEEL_ANVIL = registerSinAnvil("damaged_seething_steel_anvil", MapColor.COLOR_RED, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.SEETHING_STEEL_RESILIENCE, 4, null);
        CHIPPED_SEETHING_STEEL_ANVIL = registerSinAnvil("chipped_seething_steel_anvil", MapColor.COLOR_RED, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.SEETHING_STEEL_RESILIENCE, 4, DAMAGED_SEETHING_STEEL_ANVIL);
        SEETHING_STEEL_ANVIL = registerSinAnvil("seething_steel_anvil", MapColor.COLOR_RED, net.voxelindustry.voidheart.common.content.anvil.AnvilWear.SEETHING_STEEL_RESILIENCE, 4, CHIPPED_SEETHING_STEEL_ANVIL);
        COVETOUS_COPPER_BLOCK = registerBlock("covetous_copper_block", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_ORANGE)
                        .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        CUT_COVETOUS_COPPER = registerBlock("cut_covetous_copper", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_ORANGE)
                        .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        LISTLESS_LEAD_BLOCK = registerBlock("listless_lead_block", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);
        CUT_LISTLESS_LEAD = registerBlock("cut_listless_lead", Block::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_GRAY)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().strength(4F, 10.0F), true);

        RAVENOUS_COLLECTOR = registerBlock("ravenous_collector", RavenousCollectorBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE), RavenousStorageItemBlock::new);
        RAVENOUS_STORAGE = registerBlock("ravenous_storage", RavenousStorageBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), RavenousStorageBlockItem::new);
        // Full storages of each essence, to ease debugging
        VoidHeartItems.addCreativeVariant(RAVENOUS_STORAGE.asItem(), () -> filledStorage(EssenceRegistry.STILLNESS));
        VoidHeartItems.addCreativeVariant(RAVENOUS_STORAGE.asItem(), () -> filledStorage(EssenceRegistry.FIERY));
        VoidHeartItems.addCreativeVariant(RAVENOUS_STORAGE.asItem(), () -> filledStorage(EssenceRegistry.SUFFERING));
        VoidHeartItems.addCreativeVariant(RAVENOUS_STORAGE.asItem(), () -> filledStorage(EssenceRegistry.CONTRAVOID));
        RAVENOUS_STORAGE_MATRIX = registerBlock("ravenous_storage_matrix", RavenousStorageMatrixBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), RavenousStorageMatrixBlockItem::new);
        GREAT_RAVENOUS_STORAGE = registerBlock("great_ravenous_storage", GreatRavenousStorageBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE), (block, properties) -> new RavenousStorageBlockItem(block, properties, MODID + ".great_ravenous_storage.lore"));
        // Full shares of each essence, eight of which make a full cube
        VoidHeartItems.addCreativeVariant(GREAT_RAVENOUS_STORAGE.asItem(), () -> filledShare(EssenceRegistry.STILLNESS));
        VoidHeartItems.addCreativeVariant(GREAT_RAVENOUS_STORAGE.asItem(), () -> filledShare(EssenceRegistry.FIERY));
        VoidHeartItems.addCreativeVariant(GREAT_RAVENOUS_STORAGE.asItem(), () -> filledShare(EssenceRegistry.SUFFERING));
        VoidHeartItems.addCreativeVariant(GREAT_RAVENOUS_STORAGE.asItem(), () -> filledShare(EssenceRegistry.CONTRAVOID));
        RAVENOUS_RELAY = registerBlock("ravenous_relay", RavenousRelayBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .sound(SoundType.STONE), true);

        MALIGNANT_TORMENTER = registerBlock("malignant_tormenter", MalignantTormenterBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .sound(SoundType.SLIME_BLOCK), MalignantTormenterBlockItem::new);
        // Only ever placed by a tormenter, so it has no item
        var tormenterPart = Identifier.fromNamespaceAndPath(MODID, "malignant_tormenter_part");
        MALIGNANT_TORMENTER_PART = Registry.register(BuiltInRegistries.BLOCK, tormenterPart, new MalignantTormenterPartBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, tormenterPart))
                .mapColor(MapColor.COLOR_RED)
                .strength(1.5F, 6.0F)
                .noOcclusion()
                .noLootTable()
                .isValidSpawn(VoidHeartBlocks::never)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.SLIME_BLOCK)));

        registerDepthsBlocks();
        registerGlassedBlocks();
        registerDaedalusProps();
        registerUnderwayProps();
        registerAtelierBlocks();
        registerAthanorBlocks();

        SMALL_AZURIUM_BUNDLE = registerSmallBundle("azurium", MapColor.COLOR_BLUE, 1, 6);
        MEDIUM_AZURIUM_BUNDLE = registerMediumBundle("azurium", MapColor.COLOR_BLUE, 3, 10);
        LARGE_AZURIUM_BUNDLE = registerLargeBundle("azurium", MapColor.COLOR_BLUE, 5, 15);
        SMALL_RUBRUM_BUNDLE = registerSmallBundle("rubrum", MapColor.FIRE, 4, 5);
        MEDIUM_RUBRUM_BUNDLE = registerMediumBundle("rubrum", MapColor.FIRE, 7, 9);
        LARGE_RUBRUM_BUNDLE = registerLargeBundle("rubrum", MapColor.FIRE, 10, 14);
        SMALL_MEMORIAM_BUNDLE = registerSmallBundle("memoriam", MapColor.COLOR_ORANGE, 1, 6);
        MEDIUM_MEMORIAM_BUNDLE = registerMediumBundle("memoriam", MapColor.COLOR_ORANGE, 3, 10);
        LARGE_MEMORIAM_BUNDLE = registerLargeBundle("memoriam", MapColor.COLOR_ORANGE, 5, 14);

        VOIDSTONE_PILLAR_SLAB = generateSlab(VOIDSTONE_PILLAR, "voidstone_pillar");
        VOIDSTONE_PILLAR_STAIRS = generateStairs(VOIDSTONE_PILLAR, "voidstone_pillar");

        VOIDSTONE_STAIRS = generateStairs(VOIDSTONE, "voidstone");
        VOIDSTONE_SLAB = generateSlab(VOIDSTONE, "voidstone");
        VOIDSTONE_WALL = generateWall(VOIDSTONE, "voidstone");

        VOIDSTONE_POLISHED_STAIRS = generateStairs(VOIDSTONE_POLISHED, "voidstone_polished");
        VOIDSTONE_POLISHED_SLAB = generateSlab(VOIDSTONE_POLISHED, "voidstone_polished");
        VOIDSTONE_POLISHED_WALL = generateWall(VOIDSTONE_POLISHED, "voidstone_polished");

        VOIDSTONE_BRICKS_STAIRS = generateStairs(VOIDSTONE_BRICKS, "voidstone_bricks");
        VOIDSTONE_BRICKS_WALL = generateWall(VOIDSTONE_BRICKS, "voidstone_bricks");
        VOIDSTONE_BRICKS_SLAB = generateSlab(VOIDSTONE_BRICKS, "voidstone_bricks");

        VOIDSTONE_BRICKS_CRACKED_STAIRS = generateStairs(VOIDSTONE_BRICKS_CRACKED, "voidstone_bricks_cracked");
        VOIDSTONE_BRICKS_CRACKED_WALL = generateWall(VOIDSTONE_BRICKS_CRACKED, "voidstone_bricks_cracked");
        VOIDSTONE_BRICKS_CRACKED_SLAB = generateSlab(VOIDSTONE_BRICKS_CRACKED, "voidstone_bricks_cracked");

        VOIDSTONE_TILE_SMALL_STAIRS = generateStairs(VOIDSTONE_TILE_SMALL, "voidstone_tile_small");
        VOIDSTONE_TILE_SMALL_SLAB = generateSlab(VOIDSTONE_TILE_SMALL, "voidstone_tile_small");
        VOIDSTONE_TILE_SMALL_WALL = generateWall(VOIDSTONE_TILE_SMALL, "voidstone_tile_small");

        CUT_ARROGANT_IRON_STAIRS = generateStairs(CUT_ARROGANT_IRON, "cut_arrogant_iron");
        CUT_ARROGANT_IRON_SLAB = generateSlab(CUT_ARROGANT_IRON, "cut_arrogant_iron");
        CUT_ARROGANT_IRON_WALL = generateWall(CUT_ARROGANT_IRON, "cut_arrogant_iron");

        CUT_RAVENOUS_GOLD_STAIRS = generateStairs(CUT_RAVENOUS_GOLD, "cut_ravenous_gold");
        CUT_RAVENOUS_GOLD_SLAB = generateSlab(CUT_RAVENOUS_GOLD, "cut_ravenous_gold");
        CUT_RAVENOUS_GOLD_WALL = generateWall(CUT_RAVENOUS_GOLD, "cut_ravenous_gold");

        CUT_SEETHING_STEEL_STAIRS = generateStairs(CUT_SEETHING_STEEL, "cut_seething_steel");
        CUT_SEETHING_STEEL_SLAB = generateSlab(CUT_SEETHING_STEEL, "cut_seething_steel");
        CUT_SEETHING_STEEL_WALL = generateWall(CUT_SEETHING_STEEL, "cut_seething_steel");

        CUT_COVETOUS_COPPER_STAIRS = generateStairs(CUT_COVETOUS_COPPER, "cut_covetous_copper");
        CUT_COVETOUS_COPPER_SLAB = generateSlab(CUT_COVETOUS_COPPER, "cut_covetous_copper");
        CUT_COVETOUS_COPPER_WALL = generateWall(CUT_COVETOUS_COPPER, "cut_covetous_copper");

        CUT_LISTLESS_LEAD_STAIRS = generateStairs(CUT_LISTLESS_LEAD, "cut_listless_lead");
        CUT_LISTLESS_LEAD_SLAB = generateSlab(CUT_LISTLESS_LEAD, "cut_listless_lead");
        CUT_LISTLESS_LEAD_WALL = generateWall(CUT_LISTLESS_LEAD, "cut_listless_lead");
    }

    public static Block daedalusProp(DaedalusProp prop)
    {
        return DAEDALUS_PROPS.get(prop);
    }

    private static void registerDaedalusProps()
    {
        for (var prop : DaedalusProp.values())
        {
            var shape = switch (prop)
            {
                case BENCH -> Block.box(0, 0, 4, 16, 8, 12);
                case PLINTH -> Block.box(2, 0, 2, 14, 16, 14);
                case BUST -> Block.box(3, 0, 4, 13, 15, 12);
                case URN -> Block.box(3, 0, 3, 13, 15, 13);
                case CANDELABRUM -> Block.box(3, 0, 6, 13, 15, 10);
                case CHANDELIER -> Block.box(2, 3, 2, 14, 16, 14);
                case FRAME -> Block.box(1, 2, 15, 15, 15, 16);
                case DESK -> Block.box(0, 0, 2, 16, 15, 14);
                case LEDGERS -> Block.box(2, 0, 2, 13, 8, 12);
                case GRATE -> Block.box(0, 0, 0, 16, 16, 16);
                case VALVE -> Block.box(3, 3, 10, 13, 13, 16);
                case GROWTH -> Block.box(3, 0, 4, 13, 8, 13);
                case COT -> Block.box(0, 0, 1, 16, 5, 15);
                case ORRERY -> Block.box(2, 0, 2, 14, 15, 14);
                case LECTERN -> Block.box(2, 0, 2, 14, 15, 14);
                case CHAIR -> Block.box(2, 0, 2, 14, 16, 14);
                case HOURGLASS -> Block.box(4, 0, 4, 12, 14, 12);
                case CLOCK -> Block.box(2, 2, 13, 14, 14, 16);
                case MIRROR -> Block.box(2, 0, 14, 14, 16, 16);
                case PIPES -> Block.box(2, 0, 11, 12, 16, 16);
                case BASIN -> Block.box(2, 0, 2, 14, 9, 14);
                case CRATES -> Block.box(0, 0, 1, 16, 14, 13);
                case BRAZIER -> Block.box(2, 0, 2, 14, 10, 14);
                case CAGE -> Block.box(3, 1, 3, 13, 16, 13);
                case CANDLES -> Block.box(3, 0, 3, 13, 8, 12);
                case REMAINS -> Block.box(2, 0, 2, 14, 5, 14);
                case TABLE -> Block.box(0, 0, 1, 16, 16, 15);
                case BOOKS -> Block.box(2, 0, 2, 15, 5, 14);
                case SCONCE -> Block.box(5, 4, 9, 11, 14, 16);
                case TAPESTRY -> Block.box(1, 0, 14, 15, 15, 16);
                case CABINET -> Block.box(2, 0, 2, 14, 16, 14);
                case BARREL -> Block.box(3, 0, 3, 13, 14, 13);
                case TRUNK -> Block.box(1, 0, 2, 15, 11, 14);
                case PLANTER -> Block.box(3.5, 0, 3.5, 12.5, 15, 12.5);
                case CENSER -> Block.box(5, 3, 5, 11, 16, 11);
                case STATUE -> Block.box(3, 0, 3, 13, 16, 13);
                case SCROLLS -> Block.box(1, 4, 11, 15, 16, 16);
                case GEARS -> Block.box(2, 2, 13, 15, 15, 16);
                case GAUGE -> Block.box(3.5, 0, 12, 12.5, 13, 16);
                case CONSOLE -> Block.box(1, 0, 4, 15, 14, 15);
                case COIL -> Block.box(4, 0, 4, 12, 16, 12);
                case CONDENSER -> Block.box(2, 0, 2, 14, 16, 14);
                case FLYWHEEL -> Block.box(0.5, 0, 2, 15.5, 15, 14);
                case PISTON -> Block.box(3, 0, 3, 13, 16, 13);
                case AUTOMATON -> Block.box(2.5, 0, 1, 13.5, 12, 12);
                case LANTERN -> Block.box(4.5, 0, 4.5, 11.5, 16, 11.5);
                case WINCH -> Block.box(2, 0, 9, 16, 13, 16);
                case CELLS -> Block.box(3, 0, 3, 13, 11, 13);
                case SARCOPHAGUS -> Block.box(1, 0, 0, 15, 11, 16);
                case SARCOPHAGUS_FOOT -> Block.box(1, 0, 0.5, 15, 9, 16);
                case SARCOPHAGUS_OPEN -> Block.box(1, 0, 0, 15, 11, 16);
            };
            var sound = switch (prop)
            {
                case CANDELABRUM, CHANDELIER, GRATE, VALVE, ORRERY, CLOCK, BRAZIER, CAGE, SCONCE, CENSER -> SoundType.CHAIN;
                case CABINET -> SoundType.METAL;
                case GEARS, GAUGE, CONSOLE, COIL, CONDENSER, FLYWHEEL, PISTON, AUTOMATON, LANTERN, WINCH, CELLS -> SoundType.COPPER;
                case PIPES -> SoundType.COPPER;
                case GROWTH -> SoundType.SLIME_BLOCK;
                case LEDGERS, COT, CANDLES, BOOKS, TAPESTRY -> SoundType.WOOL;
                case LECTERN, CHAIR, CRATES, TABLE, BARREL, TRUNK, SCROLLS -> SoundType.WOOD;
                case HOURGLASS, MIRROR -> SoundType.GLASS;
                case REMAINS -> SoundType.BONE_BLOCK;
                default -> SoundType.STONE;
            };
            int light = switch (prop)
            {
                case CANDELABRUM -> 12;
                case CHANDELIER -> 15;
                case BRAZIER -> 14;
                case SCONCE -> 11;
                case LANTERN -> 4;
                case CONDENSER -> 3;
                case CELLS -> 2;
                case CANDLES -> 9;
                default -> 0;
            };
            var properties = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F, 6.0F)
                    .sound(sound)
                    .noOcclusion()
                    .lightLevel(state -> light)
                    .pushReaction(PushReaction.POPPED);
            if (!handHarvested(sound))
                properties.requiresCorrectToolForDrops();
            DAEDALUS_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new DaedalusPropBlock(blockProperties, prop, shape), properties, true));
        }
    }

    private static Block registerInkStain(String name)
    {
        var identifier = Identifier.fromNamespaceAndPath(MODID, name);
        var properties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .replaceable()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.SLIME_BLOCK)
                .setId(ResourceKey.create(Registries.BLOCK, identifier));
        return Registry.register(BuiltInRegistries.BLOCK, identifier, new InkStainBlock(properties));
    }

    private static BlockBehaviour.Properties shroudStone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .sound(SoundType.DEEPSLATE_TILES)
                .isValidSpawn((state, world, pos, type) -> false);
    }

    /** The Underway's shell cannot be broken, so that its gates and doors really bar the way. */
    private static BlockBehaviour.Properties underwayShell(MapColor color, SoundType sound)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .sound(sound)
                .isValidSpawn((state, world, pos, type) -> false);
    }

    public static Block underwayProp(UnderwayProp prop)
    {
        return UNDERWAY_PROPS.get(prop);
    }

    private static void registerUnderwayProps()
    {
        UNDERWAY_CONCRETE = registerBlock("underway_concrete", Block::new, underwayShell(MapColor.STONE, SoundType.STONE), true);
        UNDERWAY_STAINED_CONCRETE = registerBlock("underway_stained_concrete", Block::new, underwayShell(MapColor.COLOR_GRAY, SoundType.STONE), true);
        UNDERWAY_ARMOUR = registerBlock("underway_armour", Block::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        UNDERWAY_FORMED_CONCRETE = registerBlock("underway_formed_concrete", Block::new, underwayShell(MapColor.STONE, SoundType.STONE), true);
        UNDERWAY_CRACKED_CONCRETE = registerBlock("underway_cracked_concrete", Block::new, underwayShell(MapColor.STONE, SoundType.STONE), true);
        UNDERWAY_HAZARD_ARMOUR = registerBlock("underway_hazard_armour", RotatedPillarBlock::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        UNDERWAY_BLAST_GATE = registerBlock("underway_blast_gate", Block::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        UNDERWAY_HATCH = registerBlock("underway_hatch", UnderwayHatchBlock::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        UNDERWAY_EMBRASURE = registerBlock("underway_firing_slit", UnderwayEmbrasureBlock::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK).noOcclusion(), true);
        UNDERWAY_SHUTTER = registerBlock("underway_shutter", UnderwayShutterBlock::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        // Set into the shell, and as unbreakable: the wall behind a temple is still the fort's
        UNDERWAY_MOSAIC = registerBlock("underway_mosaic", UnderwayMosaicBlock::new, underwayShell(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_TILES), true);
        UNDERWAY_MOSAIC_BED = registerBlock("underway_mosaic_bed", Block::new, underwayShell(MapColor.TERRACOTTA_BROWN, SoundType.STONE), true);

        var steel = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.METAL);
        UNDERWAY_GRATING = registerBlock("underway_grating", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(3.0F, 6.0F)
                .sound(SoundType.METAL).noOcclusion().isValidSpawn((state, world, pos, type) -> false), true);
        UNDERWAY_STEEL_STAIRS = registerBlock("underway_steel_stairs", properties -> new CustomStairsBlock(UNDERWAY_ARMOUR.defaultBlockState(), properties), steel, true);
        var track = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.7F).sound(SoundType.METAL).noCollision().noOcclusion().pushReaction(PushReaction.POPPED);
        UNDERWAY_TRUNK_RAIL = registerBlock("underway_trunk_rail", UnderwayTrackBlock::new, track, true);
        UNDERWAY_TRACK_TIE = registerBlock("underway_track_tie", UnderwayTrackBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.7F).sound(SoundType.WOOD)
                .noCollision().noOcclusion().pushReaction(PushReaction.POPPED), true);
        UNDERWAY_FEEDER_RAIL = registerBlock("underway_feeder_rail", UnderwayTrackBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.7F).sound(SoundType.METAL)
                .noCollision().noOcclusion().pushReaction(PushReaction.POPPED), true);
        UNDERWAY_BALLAST = registerBlock("underway_ballast", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.8F).sound(SoundType.GRAVEL), true);
        UNDERWAY_RUBBLE = registerBlock("underway_rubble", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(SoundType.STONE), true);
        // Armour like the shell around it: a door that could be mined out would make a lockdown mean nothing
        UNDERWAY_DOOR = registerBlock("underway_door", properties -> new UnderwayDoorBlock(BlockSetType.COPPER, properties), BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(-1.0F, 3600000.0F).noOcclusion().pushReaction(PushReaction.IMMOVEABLE), true);
        // A section's locker can't be broken while sealed; once open it breaks to nothing but what it still holds
        UNDERWAY_LOCKER = registerBlock("underway_section_locker", net.voxelindustry.voidheart.common.content.underway.UnderwayLockerBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).instrument(NoteBlockInstrument.IRON_XYLOPHONE).sound(SoundType.METAL)
                .strength(-1.0F, 3600000.0F).noLootTable(), true);
        // A supply crate breaks by hand to nothing but what it holds, so the Underway's stores can't be carried off as wood
        UNDERWAY_CRATE = registerBlock("underway_supply_crate", net.voxelindustry.voidheart.common.content.underway.UnderwayCrateBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).sound(SoundType.WOOD)
                .strength(2.0F, 3.0F).noLootTable(), true);
        // Unbreakable, but a blast reaches it to burst it, so it isn't as blast proof as the shell round it
        UNDERWAY_SURGE_DOOR = registerBlock("underway_surge_door", net.voxelindustry.voidheart.common.content.underway.UnderwaySurgeDoorBlock::new,
                underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK).strength(-1.0F, 6.0F).pushReaction(PushReaction.IMMOVEABLE), true);
        for (var prop : UnderwayProp.values())
        {
            var sound = switch (prop.sound())
            {
                case METAL -> SoundType.METAL;
                case WOOD -> SoundType.WOOD;
                case CLOTH -> SoundType.WOOL;
                case STONE -> SoundType.STONE;
                case GLASS -> SoundType.GLASS;
            };
            var properties = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(1.5F, 6.0F)
                    .sound(sound)
                    .noOcclusion()
                    .lightLevel(UnderwayCellBlock.isCell(prop) ? state -> CookOff.light(state.getValue(UnderwayCellBlock.COOK)) : state -> prop.light())
                    .pushReaction(PushReaction.POPPED);
            if (!handHarvested(sound))
                properties.requiresCorrectToolForDrops();
            // A cabinet belongs to its section, so it cannot be carried off
            if (prop == UnderwayProp.BREAKER_CABINET || prop == UnderwayProp.BREAKER_CABINET_LIVE)
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new UnderwayCabinetBlock(blockProperties, prop), properties.strength(-1.0F, 3600000.0F), true));
            else if (UnderwayCellBlock.isCell(prop))
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new UnderwayCellBlock(blockProperties, prop), properties, true));
            // A main is the fort's as much as its shell, so it cannot be carried off; a blast still reaches it, to rupture it
            else if (net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock.isMain(prop))
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock(blockProperties, prop),
                        properties.strength(-1.0F, 6.0F), true));
            else if (prop == UnderwayProp.ARROW_SIGN)
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new net.voxelindustry.voidheart.common.content.underway.UnderwayArrowSignBlock(blockProperties, prop),
                        properties, true));
            // What looks like it holds something does, a little
            else if (net.voxelindustry.voidheart.common.content.underway.UnderwayStash.of(prop) != null)
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new net.voxelindustry.voidheart.common.content.underway.UnderwayStashBlock(blockProperties, prop), properties, true));
            else
                UNDERWAY_PROPS.put(prop, registerBlock(prop.id(), blockProperties -> new UnderwayPropBlock(blockProperties, prop), properties, true));
        }
    }

    /** What the Kernacian Atelier is built of, as unbreakable as the Underway's shell so its gates and door bar the way. */
    private static void registerAtelierBlocks()
    {
        ATELIER_ASHLAR = registerBlock("atelier_ashlar", Block::new, underwayShell(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS), true);
        ATELIER_FLAGS = registerBlock("atelier_flags", Block::new, underwayShell(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES), true);
        ATELIER_PLATE = registerBlock("atelier_plate", Block::new, underwayShell(MapColor.METAL, SoundType.NETHERITE_BLOCK), true);
        ATELIER_STAR_FLOOR = registerBlock("atelier_star_floor", net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock::new, underwayShell(MapColor.COLOR_BLUE, SoundType.DEEPSLATE_TILES), true);
        ATELIER_STEAM_BED = registerBlock("atelier_steam_bed", Block::new, underwayShell(MapColor.COLOR_ORANGE, SoundType.COPPER), true);
        ATELIER_PANEL = registerBlock("atelier_panel", Block::new, underwayShell(MapColor.COLOR_BROWN, SoundType.WOOD), true);
        ATELIER_PIER = registerBlock("atelier_pier", RotatedPillarBlock::new, underwayShell(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS), true);
        ATELIER_BRASS = registerBlock("atelier_brass", Block::new, underwayShell(MapColor.GOLD, SoundType.COPPER), true);
        ATELIER_COFFER = registerBlock("atelier_coffer", Block::new, underwayShell(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_TILES), true);
        ATELIER_CORNICE = registerBlock("atelier_cornice", Block::new, underwayShell(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS), true);
        ATELIER_GRILLE = registerBlock("atelier_grille", net.minecraft.world.level.block.IronBarsBlock::new, underwayShell(MapColor.GOLD, SoundType.COPPER).noOcclusion(), true);
        ATELIER_RAILING = registerBlock("atelier_railing", FenceBlock::new, underwayShell(MapColor.GOLD, SoundType.COPPER).noOcclusion(), true);
        ATELIER_STAIRS = registerBlock("atelier_stairs", properties -> new CustomStairsBlock(ATELIER_FLAGS.defaultBlockState(), properties),
                underwayShell(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES), true);
        ATELIER_PLINTH = registerBlock("atelier_plinth", Block::new, underwayShell(MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE), true);
    }

    private static void registerAthanorBlocks()
    {
        ATHANOR = registerBlock("athanor", AthanorBlock::new, athanorPart()
                .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 13 : 4),
                (block, properties) -> new LoreBlockItem(block, properties, MODID + ".athanor.lore"));
        ALEMBIC = registerBlock("alembic", AlembicBlock::new, athanorPart(), true);
        CRUCIBLE = registerBlock("crucible", CrucibleBlock::new, athanorPart(), true);
        ASPECT_INTAKE = registerBlock("aspect_intake", AspectIntakeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE), true);

        // Laid from salt rather than placed, so it has no item and drops nothing
        var saltId = Identifier.fromNamespaceAndPath(MODID, "salt_ward");
        SALT_WARD = Registry.register(BuiltInRegistries.BLOCK, saltId, new SaltWardBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, saltId))
                .mapColor(MapColor.SNOW)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .noLootTable()
                .sound(SoundType.SAND)
                .pushReaction(PushReaction.POPPED)));
        LandPathTypeRegistry.register(SALT_WARD, PathType.DAMAGE_CAUTIOUS, null);

        // Set down from a flask rather than placed, so it has no item and drops the flasks it holds
        var flasksId = Identifier.fromNamespaceAndPath(MODID, "placed_flasks");
        PLACED_FLASKS = Registry.register(BuiltInRegistries.BLOCK, flasksId, new PlacedFlasksBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, flasksId))
                .mapColor(MapColor.NONE)
                .noOcclusion()
                .strength(0.2F)
                .noLootTable()
                .sound(SoundType.GLASS)
                .pushReaction(PushReaction.POPPED)));
    }

    private static void registerGlassedBlocks()
    {
        SUN_SANDSTONE = registerBlock("sun_sandstone", Block::new, sunSandstone(), true);
        SUN_SANDSTONE_STAIRS = generateStairs(SUN_SANDSTONE, "sun_sandstone");
        SUN_SANDSTONE_SLAB = generateSlab(SUN_SANDSTONE, "sun_sandstone");
        SUN_SANDSTONE_WALL = generateWall(SUN_SANDSTONE, "sun_sandstone");
        SUN_SANDSTONE_BRICKS = registerBlock("sun_sandstone_bricks", Block::new, sunSandstone(), true);
        SUN_SANDSTONE_BRICK_STAIRS = generateStairs(SUN_SANDSTONE_BRICKS, "sun_sandstone_brick");
        SUN_SANDSTONE_BRICK_SLAB = generateSlab(SUN_SANDSTONE_BRICKS, "sun_sandstone_brick");
        SUN_SANDSTONE_BRICK_WALL = generateWall(SUN_SANDSTONE_BRICKS, "sun_sandstone_brick");
        CUT_SUN_SANDSTONE = registerBlock("cut_sun_sandstone", Block::new, sunSandstone(), true);
        CARVED_SUN_SANDSTONE = registerBlock("carved_sun_sandstone", Block::new, sunSandstone(), true);
        GLASSED_SANDSTONE = registerBlock("glassed_sandstone", Block::new, sunSandstone(), true);
        SHADOWED_SANDSTONE = registerBlock("shadowed_sandstone", ShadowedSandstoneBlock::new, sunSandstone(), true);
        SANDFALL_SOURCE = registerBlock("sandfall_source", SandfallSourceBlock::new, sunSandstone(), true);

        TURQUOISE_TILE = registerBlock("turquoise_tile", Block::new, glazedTile(MapColor.COLOR_CYAN), true);
        LAPIS_TILE = registerBlock("lapis_tile", Block::new, glazedTile(MapColor.LAPIS), true);

        FUSED_GLASS = registerBlock("fused_glass", FusedGlassBlock::new, fusedGlass(), true);
        BRITTLE_GLASS = registerBlock("brittle_glass", BrittleGlassBlock::new, fusedGlass(), true);
        SHADOWED_GLASS = registerBlock("shadowed_glass", ShadowedGlassBlock::new, fusedGlass(), true);

        VOID_SAND = registerBlock("void_sand", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .instrument(NoteBlockInstrument.SNARE)
                .sound(SoundType.SAND)
                .strength(0.5F), true);
        // Its floor sinks under each creature on its own, so its collision can't be cached
        SINKING_SAND = registerBlock("sinking_sand", SinkingSandBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .instrument(NoteBlockInstrument.SNARE)
                .sound(SoundType.SAND)
                .dynamicShape()
                .isValidSpawn(VoidHeartBlocks::never)
                .strength(0.5F), true);
        CRAB_MOUND = registerBlock("crab_mound", CrabMoundBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .sound(SoundType.SAND)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.POPPED)
                .strength(0.5F), false);
    }

    private static BlockBehaviour.Properties sunSandstone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(0.8F);
    }

    private static BlockBehaviour.Properties glazedTile(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DECORATED_POT)
                .strength(1.4F);
    }

    /** As vanilla glass, but it breaks harder, as the flash fused it a hand thick. */
    private static BlockBehaviour.Properties fusedGlass()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.6F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false);
    }

    /**
     * Voidstone banded with seething steel, so it sounds and maps like stone.
     */
    private static BlockBehaviour.Properties athanorPart()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .sound(SoundType.STONE)
                .noOcclusion()
                .requiresCorrectToolForDrops()
                .strength(4F, 10.0F);
    }

    private static void registerDepthsBlocks()
    {
        ABYSSAL_ROCK = registerBlock("abyssal_rock", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLUE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE)
                .strength(2F, 6.0F), true);
        ABYSSAL_ROCK_STAIRS = generateStairs(ABYSSAL_ROCK, "abyssal_rock");
        ABYSSAL_ROCK_SLAB = generateSlab(ABYSSAL_ROCK, "abyssal_rock");
        ABYSSAL_ROCK_WALL = generateWall(ABYSSAL_ROCK, "abyssal_rock");

        ABYSSAL_SILT = registerBlock("abyssal_silt", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.CLAY)
                .sound(SoundType.MUD)
                .strength(0.6F), true);

        LEY_SEARED_SOIL = registerBlock("ley_seared_soil", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .sound(SoundType.ROOTED_DIRT)
                .strength(0.6F), true);
        LEY_SEARED_STONE = registerBlock("ley_seared_stone", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F), true);
        // Buried near ley nodes (LeyVeinFeature): ender shards for those who dig rather than hunt
        LEY_VEINED_STONE = registerBlock("ley_veined_stone", properties -> new DropExperienceBlock(UniformInt.of(1, 3), properties), BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.0F, 3.0F), true);
        LEY_SEARED_SAND = registerBlock("ley_seared_sand", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .sound(SoundType.SAND)
                .strength(0.6F), true);
        LEY_MENHIR = registerBlock("ley_menhir", RotatedPillarBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F), true);

        SULFIDE_CRUST = registerBlock("sulfide_crust", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.BASALT)
                .lightLevel(state -> 2)
                .strength(2.5F, 6.0F), true);
        SMOKER_VENT = registerBlock("smoker_vent", SmokerVentBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.BASALT)
                .lightLevel(state -> 6)
                .strength(2.5F, 6.0F), true);

        PALLID_CORAL_BLOCK = registerCoralBlock("pallid_coral_block", MapColor.QUARTZ, 0);
        VIOLET_CORAL_BLOCK = registerCoralBlock("violet_coral_block", MapColor.COLOR_PURPLE, 0);
        LUMEN_CORAL_BLOCK = registerCoralBlock("lumen_coral_block", MapColor.DIAMOND, 7);
        PALLID_CORAL = registerGrowth("pallid_coral", MapColor.QUARTZ, 0, 14, 14);
        VIOLET_CORAL = registerGrowth("violet_coral", MapColor.COLOR_PURPLE, 0, 14, 14);
        LUMEN_CORAL = registerGrowth("lumen_coral", MapColor.DIAMOND, 8, 14, 14);
        GLOW_ALGAE = registerGrowth("glow_algae", MapColor.COLOR_CYAN, 6, 2, 16);
        BARNACLE_CRUST = registerGrowth("barnacle_crust", MapColor.TERRACOTTA_WHITE, 0, 2, 16);
        STILL_ANEMONE = registerGrowth("still_anemone", MapColor.COLOR_PINK, 5, 10, 12);

        STILL_KELP = registerBlock("still_kelp", properties -> new StrandPlantBlock(Direction.UP, properties), plantProperties(MapColor.COLOR_GREEN, 0), true);
        DRIFT_ALGAE = registerBlock("drift_algae", properties -> new StrandPlantBlock(Direction.DOWN, properties), plantProperties(MapColor.COLOR_CYAN, 0), true);
        GIANT_TUBE_WORMS = registerBlock("giant_tube_worms", TubeWormsBlock::new, plantProperties(MapColor.COLOR_RED, 0), true);
    }

    private static Block registerCoralBlock(String name, MapColor color, int light)
    {
        return registerBlock(name, Block::new, BlockBehaviour.Properties.of()
                .mapColor(color)
                .requiresCorrectToolForDrops()
                .sound(SoundType.CORAL_BLOCK)
                .lightLevel(state -> light)
                .strength(1.5F, 6.0F), true);
    }

    private static Block registerGrowth(String name, MapColor color, int light, float height, float width)
    {
        return registerBlock(name, properties -> new AttachedGrowthBlock(height, width, properties), plantProperties(color, light), true);
    }

    private static BlockBehaviour.Properties plantProperties(MapColor color, int light)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .lightLevel(state -> light)
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.WET_GRASS);
    }

    /**
     * Mined and sounding like the block it stands in for, which is also what it drops. It has no item of its own, and part of its cell is empty.
     */
    private static Block registerArmillaryBase(String name, Block original, boolean corner, VoxelShape northShape)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        var block = Registry.register(BuiltInRegistries.BLOCK, id, new ArmillaryBaseBlock(BlockBehaviour.Properties.ofFullCopy(original)
                .setId(ResourceKey.create(Registries.BLOCK, id))
                .noLootTable()
                .randomTicks()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn(VoidHeartBlocks::never)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false), original, corner, northShape));
        if (FabricDataGenHelper.ENABLED)
            MINEABLE_BLOCKS.add(block);
        return block;
    }

    /**
     * Nothing a player can stand on, push, or take home.
     */
    private static Block registerArmillaryPart(String name, Function<BlockBehaviour.Properties, Block> factory, ToIntFunction<BlockState> light)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.BLOCK, id, factory.apply(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id))
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3600000)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .lightLevel(light)
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn(VoidHeartBlocks::never)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false)));
    }

    /**
     * Trim, lamps, panels, rugs and shelves the Daedalus is furnished with, so its rooms need no vanilla blocks that look out of place.
     */
    private static void registerDaedalusDecor()
    {
        BRONZE_INLAID_VOIDSTONE = registerBlock("bronze_inlaid_voidstone", Block::new, voidstoneProperties(), true);
        IRON_INLAID_VOIDSTONE = registerBlock("iron_inlaid_voidstone", Block::new, voidstoneProperties(), true);
        VOIDSTONE_ENGRAVED_GEAR = registerBlock("voidstone_engraved_gear", Block::new, voidstoneProperties(), true);
        VOIDSTONE_ENGRAVED_EYE = registerBlock("voidstone_engraved_eye", Block::new, voidstoneProperties(), true);

        CAGED_LAMP_AMBER = registerBlock("caged_lamp_amber", Block::new, lampProperties(MapColor.COLOR_ORANGE), true);
        CAGED_LAMP_TEAL = registerBlock("caged_lamp_teal", Block::new, lampProperties(MapColor.COLOR_CYAN), true);
        CAGED_LAMP_PALE = registerBlock("caged_lamp_pale", Block::new, lampProperties(MapColor.COLOR_LIGHT_BLUE), true);

        UMBRAL_RUG = registerBlock("umbral_rug", CarpetBlock::new, rugProperties(MapColor.COLOR_BLACK), true);
        VIOLET_RUG = registerBlock("violet_rug", CarpetBlock::new, rugProperties(MapColor.COLOR_PURPLE), true);
        TEAL_RUG = registerBlock("teal_rug", CarpetBlock::new, rugProperties(MapColor.COLOR_CYAN), true);

        VOIDSTONE_BOOKSHELF = registerBlock("voidstone_bookshelf", Block::new, voidstoneProperties(), true);
        RUINED_VOIDSTONE_BOOKSHELF = registerBlock("ruined_voidstone_bookshelf", Block::new, voidstoneProperties(), true);
    }

    private static BlockBehaviour.Properties voidstoneProperties()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(1.5F, 6.0F);
    }

    private static BlockBehaviour.Properties lampProperties(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.COPPER)
                .strength(1.5F, 6.0F)
                .lightLevel(state -> 15);
    }

    private static BlockBehaviour.Properties rugProperties(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(0.1F)
                .sound(SoundType.WOOL)
                .ignitedByLava();
    }

    public static Block registerBlock(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, boolean inCreativeTab)
    {
        return registerBlock(name, factory, properties, BlockItem::new, inCreativeTab);
    }

    public static Block registerBlock(String name,
                                       Function<BlockBehaviour.Properties, Block> factory,
                                       BlockBehaviour.Properties properties,
                                       BiFunction<Block, Item.Properties, Item> itemFactory)
    {
        return registerBlock(name, factory, properties, itemFactory, true);
    }

    public static Block registerBlock(String name,
                                       Function<BlockBehaviour.Properties, Block> factory,
                                       BlockBehaviour.Properties properties,
                                       BiFunction<Block, Item.Properties, Item> itemFactory,
                                       boolean inCreativeTab)
    {
        var identifier = Identifier.fromNamespaceAndPath(MODID, name);
        var block = Registry.register(BuiltInRegistries.BLOCK, identifier, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, identifier))));
        var item = Registry.register(BuiltInRegistries.ITEM, identifier,
                itemFactory.apply(block, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, identifier)).useBlockDescriptionPrefix()));

        if (inCreativeTab)
            VoidHeartItems.CREATIVE_TAB_ITEMS.add(item);
        if (FabricDataGenHelper.ENABLED && block.defaultBlockState().requiresCorrectToolForDrops())
            MINEABLE_BLOCKS.add(block);

        return block;
    }

    /** A sin metal anvil stage, built as vanilla's anvils are, wearing into {@code worn} and glowing as its metal's block does. */
    private static Block registerSinAnvil(String name, MapColor color, float resilience, int light, @org.jspecify.annotations.Nullable Block worn)
    {
        return registerBlock(name, properties -> new net.voxelindustry.voidheart.common.content.anvil.SinAnvilBlock(properties, resilience, worn),
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .lightLevel(state -> light)
                        .requiresCorrectToolForDrops()
                        .strength(5.0F, 1200.0F)
                        .sound(SoundType.ANVIL)
                        .pushReaction(PushReaction.IMMOVEABLE), true);
    }

    /** A Marionette's painted wooden head, worn or set down like a vanilla head. */
    private static Block registerPuppetHead(String name)
    {
        return registerBlock(name, VoidSkeletonHeadBlock::new, BlockBehaviour.Properties.of()
                        .mapColor(MapColor.WOOD)
                        .instrument(NoteBlockInstrument.XYLOPHONE)
                        .strength(1)
                        .noOcclusion()
                        .pushReaction(PushReaction.POPPED)
                        .sound(SoundType.WOOD)
                        .ignitedByLava(),
                (block, properties) -> new BlockItem(block, properties.component(DataComponents.EQUIPPABLE,
                        Equippable.builder(EquipmentSlot.HEAD).setSwappable(false).build())));
    }

    private static Block registerSmallBundle(String crystal, MapColor color, int light, float height)
    {
        return registerBundle("small_" + crystal + "_bundle", color, SoundType.SMALL_AMETHYST_BUD, light, height, 4);
    }

    private static Block registerMediumBundle(String crystal, MapColor color, int light, float height)
    {
        return registerBundle("medium_" + crystal + "_bundle", color, SoundType.MEDIUM_AMETHYST_BUD, light, height, 2);
    }

    private static Block registerLargeBundle(String crystal, MapColor color, int light, float height)
    {
        return registerBundle("large_" + crystal + "_bundle", color, SoundType.AMETHYST_CLUSTER, light, height, 2);
    }

    private static Block registerBundle(String name, MapColor color, SoundType sound, int light, float height, float inset)
    {
        return registerBlock(name, properties -> new CrystalBundleBlock(height, inset, properties), BlockBehaviour.Properties.of()
                .mapColor(color)
                .forceSolidOn()
                .noOcclusion()
                .strength(1.5F)
                .lightLevel(state -> light)
                .pushReaction(PushReaction.POPPED)
                .sound(sound), true);
    }

    /**
     * Wood, cloth, glass, flesh and bone props come away in the hand; only stone and metal ask for a pickaxe before they drop.
     */
    public static boolean handHarvested(SoundType sound)
    {
        return sound == SoundType.WOOD || sound == SoundType.WOOL || sound == SoundType.GLASS || sound == SoundType.SLIME_BLOCK || sound == SoundType.BONE_BLOCK;
    }

    private static Block generateStairs(Block block, String name)
    {
        return registerBlock(name + "_stairs", properties -> new CustomStairsBlock(block.defaultBlockState(), properties), BlockBehaviour.Properties.ofFullCopy(block), true);
    }

    private static Block generateWall(Block block, String name)
    {
        return registerBlock(name + "_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(block), true);
    }

    private static Block generateSlab(Block block, String name)
    {
        return registerBlock(name + "_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(block), true);
    }

    public static Boolean never(BlockState state, BlockGetter world, BlockPos pos, EntityType<?> type)
    {
        return false;
    }

    private static ItemStack filledShare(EssenceType type)
    {
        var share = new EssenceStorage(type, GreatRavenousStorageTile.SHARE_CAPACITY);
        share.fill(type, GreatRavenousStorageTile.SHARE_CAPACITY);
        var stack = new ItemStack(GREAT_RAVENOUS_STORAGE);
        stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, share);
        return stack;
    }

    private static ItemStack filledStorage(EssenceType type)
    {
        var storage = new EssenceStorage(type, RavenousStorageTile.CAPACITY);
        storage.fill(type, RavenousStorageTile.CAPACITY);
        var stack = new ItemStack(RAVENOUS_STORAGE);
        stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, storage);
        return stack;
    }
}
