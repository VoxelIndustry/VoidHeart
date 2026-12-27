package net.voxelindustry.voidheart.data.provider;

import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.voxelindustry.voidheart.common.content.monastery.MonasteryContent;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.palace.PalaceContent;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreProp;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import java.util.List;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeClusterBlock;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CopyCrystalHabitFunction;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyDatagen;

import java.util.concurrent.CompletableFuture;

public class BlockLootsProvider extends FabricBlockLootSubProvider
{
    public BlockLootsProvider(FabricPackOutput dataOutput, CompletableFuture<HolderLookup.Provider> registriesFuture)
    {
        super(dataOutput, registriesFuture);
    }

    @Override
    public void generate()
    {
        this.dropSelf(net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent.COALESCING_PLINTH);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.AMALGAMATION_ORGAN);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.ORGAN_PIPE);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.SINEWED_ORGAN_PIPE);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.MARROWED_ORGAN_PIPE);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.KNITTED_FLESH_BLOCK);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.KNEADED_EARTH_BLOCK);
        this.dropSelf(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.ORGAN_FONT);
        add(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.WIND_CHIME, block -> createSinglePropConditionTable(block,
                net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock.HALF, DoubleBlockHalf.LOWER));
        this.dropSelf(VoidHeartBlocks.VOID_SKELETON_HEAD);
        // The halls' stone drops itself the first time it is taken; what knits back drops nothing (KnittingWalls)
        for (var block : List.of(PalatineContent.STONE, PalatineContent.STAIRS, PalatineContent.GLASS, PalatineContent.CONDUIT, PalatineContent.LIGHT,
                PalatineContent.GREEN, PalatineContent.SOCKET, PalatineContent.MOSAIC, PalatineContent.MOSAIC_SLATE, PalatineContent.MOSAIC_GREEN,
                PalatineContent.CARVED, PalatineContent.CARVED_DARK, PalatineContent.GLYPH, PalatineContent.REEDED, PalatineContent.METAL, PalatineContent.LEAF,
                PalatineContent.CRACKED, PalatineContent.SCORCHED, PalatineContent.LIGHT_DARK, PalatineContent.GLYPH_DARK, WreckContent.PLATE, WreckContent.PLATE_TORN,
                WreckContent.PLATE_STAIRS, WreckContent.GIRDER, WreckContent.GRILLE, WreckContent.LENS))
            this.dropSelf(block);
        // A fallen shard's crystal is too much of the seat's power to carry off whole: it breaks to nothing
        this.add(PalatineContent.SHARD, noDrop());
        this.dropSelf(VoidHeartBlocks.INGROWN_KNOT);
        this.dropSelf(VoidHeartBlocks.CONDUCTOR_COIL);
        this.dropSelf(VoidHeartBlocks.STOKER_WHISTLE);
        this.dropSelf(VoidHeartBlocks.MARSHAL_LAMP);
        this.dropSelf(VoidHeartBlocks.GUNLAYER_RANGEFINDER);
        this.dropSelf(VoidHeartBlocks.CRIER_BELL);
        this.dropSelf(VoidHeartBlocks.DIVER_HELMET);
        this.dropSelf(VoidHeartBlocks.REGISTRAR_LEDGER);
        this.dropSelf(VoidHeartBlocks.PENDULUM_EYE);
        this.dropSelf(VoidHeartBlocks.MARIONETTE_SOLDIER_HEAD);
        this.dropSelf(VoidHeartBlocks.MARIONETTE_DANCER_HEAD);
        this.dropSelf(VoidHeartBlocks.MARIONETTE_JESTER_HEAD);
        this.dropSelf(VoidHeartBlocks.LEY_SEARED_SOIL);
        this.dropSelf(VoidHeartBlocks.LEY_SEARED_STONE);
        this.add(VoidHeartBlocks.LEY_VEINED_STONE, block -> createSilkTouchDispatchTable(block, applyExplosionDecay(block,
                LootItem.lootTableItem(VoidHeartItems.ENDER_SHARD)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2)))
                        .apply(ApplyBonusCount.addOreBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE))))));
        this.dropSelf(VoidHeartBlocks.LEY_SEARED_SAND);
        this.dropSelf(VoidHeartBlocks.LEY_MENHIR);
        this.dropSelf(VoidHeartBlocks.ARMILLARY_CORE);
        this.dropSelf(VoidHeartBlocks.CUT_RAVENOUS_GOLD);
        this.dropSelf(VoidHeartBlocks.RAVENOUS_GOLD_BLOCK);
        this.dropSelf(VoidHeartBlocks.OCULUS_TABLE);
        this.dropSelf(VoidHeartBlocks.VILE_FLESH);
        this.dropSelf(VoidHeartBlocks.VILE_FLESH_BRUISED);
        InvasionDatagen.loot(this);
        this.dropSelf(VoidHeartBlocks.BEHOLDER);
        this.dropSelf(VoidHeartBlocks.ATHANOR);
        this.dropSelf(VoidHeartBlocks.ALEMBIC);
        this.dropSelf(VoidHeartBlocks.CRUCIBLE);
        this.dropSelf(VoidHeartBlocks.ASPECT_INTAKE);
        // Both keep the essence in their tanks on the item
        this.add(RuneContent.GRAVING_TABLE, this::keepingEssence);
        this.add(RuneContent.RUNE_PEDESTAL, this::keepingEssence);
        this.dropSelf(VoidHeartBlocks.COGITANT);
        this.dropSelf(VoidHeartBlocks.VOID_LOOM);
        this.dropSelf(VoidHeartBlocks.MENDING_ALTAR);
        // Keeps its name, so a moved anchor is still found under it
        this.add(VoidHeartBlocks.WROUGHT_ANCHOR, this::createNameableBlockEntityTable);
        this.add(VoidHeartBlocks.VOID_DOOR, this::createDoorTable);
        for (var prop : DaedalusProp.values())
            this.dropSelf(VoidHeartBlocks.daedalusProp(prop));
        for (var prop : UnderwayProp.values())
        {
            // An armed cell case broken by hand is defused and gone; only one that was never armed is carried off
            if (UnderwayCellBlock.isCell(prop))
                add(VoidHeartBlocks.underwayProp(prop), block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(block)
                                .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(UnderwayCellBlock.ARMED, false)))))));
            // Ink on the floor scrapes away to nothing
            else if (prop == UnderwayProp.INK_DRIPS || prop == UnderwayProp.INK_DRIPS_FADED)
                this.add(VoidHeartBlocks.underwayProp(prop), noDrop());
            else
                this.dropSelf(VoidHeartBlocks.underwayProp(prop));
        }
        for (var prop : AtelierProp.values())
            if (prop.isSingle() && !prop.isFixed())
                this.dropSelf(AtelierContent.prop(prop));
        this.dropSelf(AtelierContent.ASPHODEL);
        for (var block : List.of(VoidHeartBlocks.UNDERWAY_GRATING, VoidHeartBlocks.UNDERWAY_STEEL_STAIRS, VoidHeartBlocks.UNDERWAY_TRUNK_RAIL, VoidHeartBlocks.UNDERWAY_TRACK_TIE,
                VoidHeartBlocks.UNDERWAY_FEEDER_RAIL, VoidHeartBlocks.UNDERWAY_BALLAST, VoidHeartBlocks.UNDERWAY_RUBBLE))
            this.dropSelf(block);
        this.add(VoidHeartBlocks.UNDERWAY_DOOR, this::createDoorTable);

        for (var anvil : List.of(VoidHeartBlocks.ARROGANT_IRON_ANVIL, VoidHeartBlocks.CHIPPED_ARROGANT_IRON_ANVIL, VoidHeartBlocks.DAMAGED_ARROGANT_IRON_ANVIL,
                VoidHeartBlocks.SEETHING_STEEL_ANVIL, VoidHeartBlocks.CHIPPED_SEETHING_STEEL_ANVIL, VoidHeartBlocks.DAMAGED_SEETHING_STEEL_ANVIL))
            this.dropSelf(anvil);
        dropMetalFamily(VoidHeartBlocks.SEETHING_STEEL_BLOCK, VoidHeartBlocks.CUT_SEETHING_STEEL,
                VoidHeartBlocks.CUT_SEETHING_STEEL_STAIRS, VoidHeartBlocks.CUT_SEETHING_STEEL_SLAB, VoidHeartBlocks.CUT_SEETHING_STEEL_WALL);
        dropMetalFamily(VoidHeartBlocks.COVETOUS_COPPER_BLOCK, VoidHeartBlocks.CUT_COVETOUS_COPPER,
                VoidHeartBlocks.CUT_COVETOUS_COPPER_STAIRS, VoidHeartBlocks.CUT_COVETOUS_COPPER_SLAB, VoidHeartBlocks.CUT_COVETOUS_COPPER_WALL);
        dropMetalFamily(VoidHeartBlocks.LISTLESS_LEAD_BLOCK, VoidHeartBlocks.CUT_LISTLESS_LEAD,
                VoidHeartBlocks.CUT_LISTLESS_LEAD_STAIRS, VoidHeartBlocks.CUT_LISTLESS_LEAD_SLAB, VoidHeartBlocks.CUT_LISTLESS_LEAD_WALL);

        dropDepths();
        dropGlassed();
        dropSaltPits();
        for (var block : List.of(ShoresContent.BONE_SAND, ShoresContent.BLACK_GLASS, ShoresContent.TIDE_GLASS, ShoresContent.TIDE_GLASS_PANE, ShoresContent.ASH_SOIL, ShoresContent.SHORE_ROCK,
                ShoresContent.PALE_ASHLAR, ShoresContent.PALE_ASHLAR_STAIRS, ShoresContent.BLED_ASHLAR, ShoresContent.RUNE_CUT_ASHLAR, ShoresContent.PALE_FLAGSTONE,
                ShoresContent.PALE_NICHE, ShoresContent.FIELD_CANVAS, ShoresContent.FIELD_CANVAS_STAIRS, ShoresContent.TRANSPORT_HULL,
                ShoresContent.TRANSPORT_HULL_STAIRS, ShoresContent.SCORCHED_TRANSPORT_HULL, ShoresContent.WEEPING_MENHIR,
                ShoresContent.BARQUE_OAR, ShoresContent.LAMP_POST, ShoresContent.TALLY_STELA, ShoresContent.LEDGER_STONE, ShoresContent.ALMS_TABLE))
            dropSelf(block);
        add(ShoresContent.FIELD_CANVAS_SLAB, this::createSlabItemTable);
        dropSelf(ShoresContent.SURVEY_STAKE);
        add(ShoresContent.SURVEY_CAIRN, block -> createSinglePropConditionTable(block, net.voxelindustry.voidheart.common.content.shores.survey.SurveyCairnBlock.HALF,
                DoubleBlockHalf.LOWER));
        dropOther(ShoresContent.TRODDEN_ASH, ShoresContent.ASH_SOIL);
        dropOther(ShoresContent.TARN_CRUST, ShoresContent.ASH_SOIL);
        dropOther(ShoresContent.PALE_RELIEF, ShoresContent.PALE_ASHLAR);
        add(ShoresContent.KILN_CRUCIBLE, block -> LootTable.lootTable()
                .withPool(applyExplosionCondition(block, LootPool.lootPool().add(LootItem.lootTableItem(VoidHeartItems.BLACK_BLOOD))))
                .withPool(applyExplosionCondition(block, LootPool.lootPool().add(LootItem.lootTableItem(VoidHeartItems.PILGRIM_CLOTH)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))))
                .withPool(applyExplosionCondition(block, LootPool.lootPool().add(LootItem.lootTableItem(ShoresContent.TIDE_GLASS)))));
        dropGeode();
        dropStainedGlass();
        dropTheatre();
        dropFoundry();
        dropCathedral();
        dropForest();
        dropMycosis();
        dropDaedalusDecor();
        EnergyDatagen.loot(this);
        net.voxelindustry.voidheart.common.content.allicium.AlliciumDatagen.loot(this);

        dropBundles();
    }

    private void dropDepths()
    {
        for (var stone : java.util.List.of(RimeContent.RIME_STONE, RimeContent.RIME_STONE_BRICKS, RimeContent.RIME_STONE_BRICKS_STAIRS, RimeContent.RIME_STONE_BRICKS_WALL,
                RimeContent.CRACKED_RIME_STONE_BRICKS, RimeContent.FROSTED_RIME_STONE_BRICKS, RimeContent.CHISELED_RIME_STONE, RimeContent.POLISHED_RIME_STONE,
                RimeContent.RIME_FLAGSTONES, RimeContent.RIME_STONE_PILLAR))
            this.dropSelf(stone);
        this.add(RimeContent.RIME_STONE_BRICKS_SLAB, this::createSlabItemTable);
        // Rime is gone the moment it is touched, and void-ice only comes away whole under silk touch
        this.add(RimeContent.RIME_CRUST, noDrop());
        this.dropWhenSilkTouch(RimeContent.VOID_ICE);
        for (var block : java.util.List.of(MonasteryContent.PILLAR_ROCK, MonasteryContent.PILLAR_ROCK_STAIRS, MonasteryContent.PILLAR_ROCK_WALL,
                MonasteryContent.PILLAR_FLAGSTONES, MonasteryContent.WHITEWASH, MonasteryContent.STAINED_WHITEWASH, MonasteryContent.FLAKING_WHITEWASH,
                MonasteryContent.ROOF_TILES, MonasteryContent.ROOF_TILE_STAIRS, MonasteryContent.GALLERY_PLANKS, MonasteryContent.GALLERY_BEAM,
                MonasteryContent.GALLERY_FENCE, MonasteryContent.ICON_PANEL, MonasteryContent.NETTING, MonasteryContent.BELL_YOKE))
            this.dropSelf(block);
        this.add(MonasteryContent.PILLAR_ROCK_SLAB, this::createSlabItemTable);
        this.add(MonasteryContent.ROOF_TILE_SLAB, this::createSlabItemTable);
        // Crumbling rock that holds when mined is only the pillar's rock
        this.dropOther(MonasteryContent.CRUMBLING_ROCK, MonasteryContent.PILLAR_ROCK);
        this.dropSelf(VoidHeartBlocks.ABYSSAL_ROCK);
        this.dropSelf(VoidHeartBlocks.ABYSSAL_ROCK_STAIRS);
        this.add(VoidHeartBlocks.ABYSSAL_ROCK_SLAB, this::createSlabItemTable);
        this.dropSelf(VoidHeartBlocks.ABYSSAL_ROCK_WALL);
        this.dropSelf(VoidHeartBlocks.ABYSSAL_SILT);
        this.dropSelf(VoidHeartBlocks.SULFIDE_CRUST);
        // Only silk touch lifts a vent whole, anything else leaves the crust around it
        add(VoidHeartBlocks.SMOKER_VENT, block -> createSingleItemTableWithSilkTouch(block, VoidHeartBlocks.SULFIDE_CRUST));
        this.dropSelf(VoidHeartBlocks.PALLID_CORAL_BLOCK);
        this.dropSelf(VoidHeartBlocks.VIOLET_CORAL_BLOCK);
        this.dropSelf(VoidHeartBlocks.LUMEN_CORAL_BLOCK);
        this.dropSelf(VoidHeartBlocks.PALLID_CORAL);
        this.dropSelf(VoidHeartBlocks.VIOLET_CORAL);
        this.dropSelf(VoidHeartBlocks.LUMEN_CORAL);
        this.dropSelf(VoidHeartBlocks.STILL_KELP);
        this.dropSelf(VoidHeartBlocks.DRIFT_ALGAE);
        this.dropSelf(VoidHeartBlocks.GLOW_ALGAE);
        this.dropSelf(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.TRELLIS);
        this.dropSelf(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GRAFTING_BENCH);
        // A root cell is soil the glebe grew through, and gives the dirt back
        this.dropOther(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_ROOT, net.minecraft.world.level.block.Blocks.DIRT);
        this.dropSelf(VoidHeartBlocks.STILL_ANEMONE);
        this.dropSelf(VoidHeartBlocks.BARNACLE_CRUST);
        add(VoidHeartBlocks.GIANT_TUBE_WORMS, block -> createSinglePropConditionTable(block, DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
    }

    /**
     * Glass and glaze keep without silk touch, as the heat that made them already set them. Brittle glass lifted whole is only fused glass, and a
     * sandfall's lip or a patch of sinking sand is plain stone and sand unless silk touch takes it.
     */
    private void dropGlassed()
    {
        for (var block : List.of(VoidHeartBlocks.SUN_SANDSTONE, VoidHeartBlocks.SUN_SANDSTONE_STAIRS, VoidHeartBlocks.SUN_SANDSTONE_WALL,
                VoidHeartBlocks.SUN_SANDSTONE_BRICKS, VoidHeartBlocks.SUN_SANDSTONE_BRICK_STAIRS, VoidHeartBlocks.SUN_SANDSTONE_BRICK_WALL,
                VoidHeartBlocks.CUT_SUN_SANDSTONE, VoidHeartBlocks.CARVED_SUN_SANDSTONE, VoidHeartBlocks.GLASSED_SANDSTONE, VoidHeartBlocks.SHADOWED_SANDSTONE,
                VoidHeartBlocks.TURQUOISE_TILE, VoidHeartBlocks.LAPIS_TILE, VoidHeartBlocks.FUSED_GLASS, VoidHeartBlocks.SHADOWED_GLASS, VoidHeartBlocks.VOID_SAND))
            dropSelf(block);
        add(VoidHeartBlocks.SUN_SANDSTONE_SLAB, this::createSlabItemTable);
        add(VoidHeartBlocks.SUN_SANDSTONE_BRICK_SLAB, this::createSlabItemTable);
        dropOther(VoidHeartBlocks.BRITTLE_GLASS, VoidHeartBlocks.FUSED_GLASS);
        add(VoidHeartBlocks.SANDFALL_SOURCE, block -> createSingleItemTableWithSilkTouch(block, VoidHeartBlocks.SUN_SANDSTONE));
        add(VoidHeartBlocks.SINKING_SAND, block -> createSingleItemTableWithSilkTouch(block, VoidHeartBlocks.VOID_SAND));
    }

    /**
     * Salt blocks keep as they are and give no salt for alchemy. Rotten timber and a wreck come apart into nothing, a seep is only cut salt, and spilled
     * ore, or a cart broken before it runs, gives Covetous Copper nuggets.
     */
    private void dropSaltPits()
    {
        for (var block : List.of(SaltPitsContent.ROCK_SALT, SaltPitsContent.PIT_ROCK, SaltPitsContent.SALT_BRICKS, SaltPitsContent.SALT_BRICK_STAIRS,
                SaltPitsContent.SALT_BRICK_WALL, SaltPitsContent.CUT_SALT, SaltPitsContent.CARVED_SALT, SaltPitsContent.SALT_PILLAR, SaltPitsContent.SALT_GLOW,
                SaltPitsContent.SALT_CHANDELIER))
            dropSelf(block);
        add(SaltPitsContent.SALT_BRICK_SLAB, this::createSlabItemTable);
        add(SaltPitsContent.ROTTEN_TIMBER, noDrop());
        add(SaltPitsContent.CART_WRECK, noDrop());
        dropOther(SaltPitsContent.FIREDAMP_SEEP, SaltPitsContent.CUT_SALT);
        add(SaltPitsContent.SPILLED_ORE, this::nuggets);
        add(SaltPitsContent.ORE_CART, this::nuggets);
    }

    private net.minecraft.world.level.storage.loot.LootTable.Builder nuggets(net.minecraft.world.level.block.Block block)
    {
        return createSingleItemTable(SaltPitsContent.COVETOUS_COPPER_NUGGET, ContextIntProviders.between(1, 3))
                .apply(ApplyBonusCount.addOreBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE)));
    }

    /** A window comes out whole, whichever of its blocks is broken, so only its first drops it. */
    private void dropStainedGlass()
    {
        dropSelf(StainedGlassContent.LEADED_GLASS);
        dropSelf(StainedGlassContent.LEADED_GLASS_PANE);
        for (var glass : StainedGlass.ALL)
        {
            var window = StainedGlassContent.window(glass);
            add(window, block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool().add(LootItem.lootTableItem(block)
                    .when(MatchBlock.blockMatches(this.blocks, block, StatePropertiesPredicate.Builder.properties().hasProperty(window.tileProperty(), 0)))))));
        }
    }

    /**
     * The city's stone, glass and rind drop themselves. A geode cluster gives one shard of its crystal, in its habit, and never itself; resonant
     * and singing crystal and spikes give nothing, so nothing found shattered is worth anything.
     */
    private void dropGeode()
    {
        for (var block : List.of(GeodeContent.NOUVEAU_STONE, GeodeContent.NOUVEAU_STONE_BRICKS, GeodeContent.NOUVEAU_STONE_BRICK_STAIRS,
                GeodeContent.NOUVEAU_STONE_BRICK_WALL, GeodeContent.CARVED_NOUVEAU_STONE, GeodeContent.NOUVEAU_STONE_PILLAR, GeodeContent.GREEN_BRONZE,
                GeodeContent.CANOPY_GLASS, GeodeContent.CANOPY_GLASS_PANE, GeodeContent.MOSAIC_TILE, GeodeContent.BROKEN_MOSAIC_TILE, GeodeContent.GEODE_RIND))
            dropSelf(block);
        add(GeodeContent.NOUVEAU_STONE_BRICK_SLAB, this::createSlabItemTable);

        var cluster = GeodeContent.GEODE_CLUSTER;
        var table = LootTable.lootTable();
        for (var crystal : GeodeCrystal.values())
        {
            table.withPool(applyExplosionCondition(cluster, LootPool.lootPool()
                    .setRolls(ContextIntProviders.exactly(1))
                    .add(LootItem.lootTableItem(CrystalBundles.shard(crystal.kind()))
                            .when(MatchBlock.blockMatches(this.blocks, cluster, StatePropertiesPredicate.Builder.properties().hasProperty(GeodeClusterBlock.CRYSTAL, crystal)))
                            .apply(CopyCrystalHabitFunction.copy()))));
        }
        add(cluster, table);
        add(GeodeContent.RESONANT_CRYSTAL, noDrop());
        add(GeodeContent.SINGING_CRYSTAL, noDrop());
        add(GeodeContent.CRYSTAL_SPIKES, noDrop());
    }

    /**
     * The theatre's building blocks and props come away whole. A trap is only a stage board once out of its frame, a lift's boards likewise, and what is
     * left of a fallen chandelier is its gilding, a few nuggets of Ravenous Gold. Chandeliers and limelights give nothing: they come down or break.
     */
    private void dropTheatre()
    {
        for (var block : List.of(TheatreContent.THEATRE_PLASTER, TheatreContent.THEATRE_PLASTER_STAIRS, TheatreContent.THEATRE_PLASTER_WALL,
                TheatreContent.PLASTER_PANEL, TheatreContent.GILT_CORNICE, TheatreContent.PLASTER_PILASTER, TheatreContent.CRIMSON_VELVET,
                TheatreContent.STAGE_BOARDS, TheatreContent.STAGE_BOARD_STAIRS, TheatreContent.FLY_TIMBER, TheatreContent.FLY_TIMBER_BEAM,
                TheatreContent.THEATRE_MARBLE, TheatreContent.THEATRE_MARBLE_STAIRS, TheatreContent.MARBLE_INLAY, TheatreContent.LIFT_WINCH))
            dropSelf(block);
        for (var slab : List.of(TheatreContent.THEATRE_PLASTER_SLAB, TheatreContent.STAGE_BOARD_SLAB, TheatreContent.THEATRE_MARBLE_SLAB))
            add(slab, this::createSlabItemTable);
        // A ceiling tile drops as the piece the item shows; placed again it takes the piece its new position calls for
        dropSelf(TheatreContent.PAINTED_CEILING);
        dropOther(TheatreContent.STAGE_TRAP, TheatreContent.STAGE_BOARDS);
        dropOther(TheatreContent.STAGE_LIFT, TheatreContent.STAGE_BOARDS);
        add(TheatreContent.CHANDELIER, noDrop());
        add(TheatreContent.LIMELIGHT, noDrop());
        for (var prop : TheatreProp.values())
        {
            if (prop != TheatreProp.CHANDELIER_WRECK)
                dropSelf(TheatreContent.prop(prop));
        }
        add(TheatreContent.prop(TheatreProp.CHANDELIER_WRECK), block -> LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .add(LootItem.lootTableItem(VoidHeartItems.RAVENOUS_GOLD_NUGGET)
                        .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 5)))))));

        // A trap tile is cut sandstone to whoever lifts it; the gates' gold stays where it was set
        dropOther(PalaceContent.TRAP_TILE, net.minecraft.world.level.block.Blocks.CUT_SANDSTONE);
        add(PalaceContent.PORTCULLIS_HOUSING, noDrop());
        add(PalaceContent.PORTCULLIS, noDrop());

        // The Void Temple's vein and phasing stone only come away whole under silk touch, otherwise as the stone they are cut from; the monolith's eye
        // dies with it, as a broken monolith gives nothing
        add(net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent.BREATHING_VEIN,
                block -> createSingleItemTableWithSilkTouch(block, VoidHeartBlocks.ELDRITCH_VOIDSTONE));
        add(net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent.PHASING_VOIDSTONE,
                block -> createSingleItemTableWithSilkTouch(block, VoidHeartBlocks.VOIDSTONE_POLISHED));
        add(net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent.WATCHING_MONOLITH, noDrop());
    }

    /**
     * A censer's anchor breaks back into the vault's stone, a broken pane into nothing, and a rack comes away whole, snuffed or not.
     */
    private void dropCathedral()
    {
        add(net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.CENSER,
                block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.STONE_BRICKS));
        dropWhenSilkTouch(net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.BROKEN_LANCET);
        dropSelf(net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.VOTIVE_RACK);
    }

    private void dropForest()
    {
        add(net.voxelindustry.voidheart.common.content.forest.ForestContent.TIDE_SPRING,
                block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.MUD));
        dropWhenSilkTouch(net.voxelindustry.voidheart.common.content.forest.ForestContent.SNARE_ROOT);
    }

    /**
     * A puffball only comes away under silk touch, and ember mycelium otherwise breaks into the netherrack it grew over.
     */
    private void dropMycosis()
    {
        dropWhenSilkTouch(net.voxelindustry.voidheart.common.content.mycosis.MycosisContent.SPORE_PUFFBALL);
        add(net.voxelindustry.voidheart.common.content.mycosis.MycosisContent.EMBER_MYCELIUM,
                block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.NETHERRACK));
    }

    /**
     * The Foundry's machines only come away whole under silk touch. A die otherwise breaks back into the basalt bed it was cast on, and a press or belt
     * into nothing, so a Foundry is never a mine of parts.
     */
    private void dropFoundry()
    {
        dropWhenSilkTouch(net.voxelindustry.voidheart.common.content.foundry.FoundryContent.DROP_PRESS);
        add(net.voxelindustry.voidheart.common.content.foundry.FoundryContent.PRESS_DIE,
                block -> createSingleItemTableWithSilkTouch(block, net.minecraft.world.level.block.Blocks.SMOOTH_BASALT));
        dropWhenSilkTouch(net.voxelindustry.voidheart.common.content.foundry.FoundryContent.CONVEYOR);
    }

    private void dropDaedalusDecor()
    {
        this.dropSelf(VoidHeartBlocks.BRONZE_INLAID_VOIDSTONE);
        this.dropSelf(VoidHeartBlocks.IRON_INLAID_VOIDSTONE);
        this.dropSelf(VoidHeartBlocks.VOIDSTONE_ENGRAVED_GEAR);
        this.dropSelf(VoidHeartBlocks.VOIDSTONE_ENGRAVED_EYE);
        this.dropSelf(VoidHeartBlocks.VOIDSTONE_GLYPHS);
        this.dropSelf(VoidHeartBlocks.VOIDSTONE_STARRED);
        this.dropSelf(VoidHeartBlocks.CAGED_LAMP_AMBER);
        this.dropSelf(VoidHeartBlocks.CAGED_LAMP_TEAL);
        this.dropSelf(VoidHeartBlocks.CAGED_LAMP_PALE);
        this.dropSelf(VoidHeartBlocks.UMBRAL_RUG);
        this.dropSelf(VoidHeartBlocks.VIOLET_RUG);
        this.dropSelf(VoidHeartBlocks.TEAL_RUG);
        // Like a vanilla bookshelf, only silk touch lifts it whole, and a ruined one has a single book left worth keeping
        add(VoidHeartBlocks.VOIDSTONE_BOOKSHELF, block -> createSingleItemTableWithSilkTouch(block, Items.BOOK, ContextIntProviders.exactly(3)));
        add(VoidHeartBlocks.RUINED_VOIDSTONE_BOOKSHELF, block -> createSingleItemTableWithSilkTouch(block, Items.BOOK, ContextIntProviders.exactly(1)));
        // A cistern's intake only comes away whole under silk touch, and keeps drawing wherever it is set
        dropWhenSilkTouch(VoidHeartBlocks.CISTERN_INTAKE);
        dropWhenSilkTouch(VoidHeartBlocks.SPEAKING_HORN);
        // A catalogue drawer only comes away whole under silk touch, and whatever it held falls out before it
        dropWhenSilkTouch(VoidHeartBlocks.CATALOGUE_DRAWER);
        dropWhenSilkTouch(VoidHeartBlocks.ARC_COLLAR);
        dropWhenSilkTouch(VoidHeartBlocks.STACK_END);
    }

    /**
     * A bundle always comes away whole, in the hand or under any tool, keeping its habit and what it soaked. Shards come only from breaking it in the grid, into exactly
     * its worth, so neither a slip of the pickaxe nor fortune ever changes how much crystal there is.
     */
    private void dropBundles()
    {
        for (var kind : CrystalKind.values())
        {
            for (var size : BundleSize.values())
            {
                var bundle = CrystalBundles.bundle(kind, size);
                add(bundle, createSingleItemTable(bundle).apply(CopyCrystalHabitFunction.copy()));
            }
        }
    }

    private void dropMetalFamily(Block block, Block cut, Block stairs, Block slab, Block wall)
    {
        this.dropSelf(block);
        this.dropSelf(cut);
        this.dropSelf(stairs);
        this.add(slab, this::createSlabItemTable);
        this.dropSelf(wall);
    }

    private LootTable.Builder keepingEssence(Block block)
    {
        return LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(block)
                        .apply(CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                .include(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE)))));
    }
}
