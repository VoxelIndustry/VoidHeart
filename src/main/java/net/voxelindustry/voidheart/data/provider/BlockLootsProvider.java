package net.voxelindustry.voidheart.data.provider;

import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import java.util.List;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CopyCrystalHabitFunction;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundleBlock;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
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
        this.dropSelf(VoidHeartBlocks.VOID_SKELETON_HEAD);
        this.dropSelf(VoidHeartBlocks.LEY_SEARED_SOIL);
        this.dropSelf(VoidHeartBlocks.LEY_SEARED_STONE);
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
        this.dropSelf(RuneContent.GRAVING_TABLE);
        this.dropSelf(RuneContent.RUNE_PEDESTAL);
        this.dropSelf(VoidHeartBlocks.COGITANT);
        this.dropSelf(VoidHeartBlocks.VOID_LOOM);
        this.dropSelf(VoidHeartBlocks.MENDING_ALTAR);
        // Keeps its name, so a moved anchor is still found under it
        this.add(VoidHeartBlocks.WROUGHT_ANCHOR, this::createNameableBlockEntityTable);
        this.add(VoidHeartBlocks.VOID_DOOR, this::createDoorTable);
        for (var prop : DaedalusProp.values())
            this.dropSelf(VoidHeartBlocks.daedalusProp(prop));
        for (var prop : UnderwayProp.values())
            this.dropSelf(VoidHeartBlocks.underwayProp(prop));
        for (var prop : AtelierProp.values())
            if (prop.isSingle() && !prop.isFixed())
                this.dropSelf(AtelierContent.prop(prop));
        for (var block : List.of(VoidHeartBlocks.UNDERWAY_GRATING, VoidHeartBlocks.UNDERWAY_STEEL_STAIRS, VoidHeartBlocks.UNDERWAY_TRUNK_RAIL, VoidHeartBlocks.UNDERWAY_TRACK_TIE,
                VoidHeartBlocks.UNDERWAY_FEEDER_RAIL, VoidHeartBlocks.UNDERWAY_BALLAST, VoidHeartBlocks.UNDERWAY_RUBBLE))
            this.dropSelf(block);
        this.add(VoidHeartBlocks.UNDERWAY_DOOR, this::createDoorTable);

        dropMetalFamily(VoidHeartBlocks.SEETHING_STEEL_BLOCK, VoidHeartBlocks.CUT_SEETHING_STEEL,
                VoidHeartBlocks.CUT_SEETHING_STEEL_STAIRS, VoidHeartBlocks.CUT_SEETHING_STEEL_SLAB, VoidHeartBlocks.CUT_SEETHING_STEEL_WALL);
        dropMetalFamily(VoidHeartBlocks.COVETOUS_COPPER_BLOCK, VoidHeartBlocks.CUT_COVETOUS_COPPER,
                VoidHeartBlocks.CUT_COVETOUS_COPPER_STAIRS, VoidHeartBlocks.CUT_COVETOUS_COPPER_SLAB, VoidHeartBlocks.CUT_COVETOUS_COPPER_WALL);
        dropMetalFamily(VoidHeartBlocks.LISTLESS_LEAD_BLOCK, VoidHeartBlocks.CUT_LISTLESS_LEAD,
                VoidHeartBlocks.CUT_LISTLESS_LEAD_STAIRS, VoidHeartBlocks.CUT_LISTLESS_LEAD_SLAB, VoidHeartBlocks.CUT_LISTLESS_LEAD_WALL);

        dropDepths();
        dropDaedalusDecor();
        EnergyDatagen.loot(this);

        dropBundles(VoidHeartItems.AZURIUM_SHARD, VoidHeartBlocks.SMALL_AZURIUM_BUNDLE, VoidHeartBlocks.MEDIUM_AZURIUM_BUNDLE, VoidHeartBlocks.LARGE_AZURIUM_BUNDLE);
        dropBundles(VoidHeartItems.RUBRUM_SHARD, VoidHeartBlocks.SMALL_RUBRUM_BUNDLE, VoidHeartBlocks.MEDIUM_RUBRUM_BUNDLE, VoidHeartBlocks.LARGE_RUBRUM_BUNDLE);
        dropBundles(VoidHeartItems.MEMORIAM_SHARD, VoidHeartBlocks.SMALL_MEMORIAM_BUNDLE, VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE, VoidHeartBlocks.LARGE_MEMORIAM_BUNDLE);
    }

    private void dropDepths()
    {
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
        this.dropSelf(VoidHeartBlocks.STILL_ANEMONE);
        this.dropSelf(VoidHeartBlocks.BARNACLE_CRUST);
        add(VoidHeartBlocks.GIANT_TUBE_WORMS, block -> createSinglePropConditionTable(block, DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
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
    }

    private void dropBundles(Item shard, Block small, Block medium, Block large)
    {
        dropBundle(small, shard, 1, 1, BundleSize.SMALL);
        dropBundle(medium, shard, 1, 2, BundleSize.MEDIUM);
        dropBundle(large, shard, 2, 4, BundleSize.LARGE);
    }

    /**
     * Silk touch keeps the bundle whole. Anything else breaks a world bundle into shards that fortune multiplies, and a bundle grown in a cradle into
     * exactly the shards that grew it, so regrowing never makes crystal. Either way the drops keep its habit.
     */
    private void dropBundle(Block bundle, Item shard, int min, int max, BundleSize size)
    {
        var fromTheWorld = MatchBlock.blockMatches(blocks, bundle,
                StatePropertiesPredicate.Builder.properties().hasProperty(CrystalBundleBlock.HABIT, CrystalHabit.NONE));
        var worldShards = applyExplosionDecay(bundle, LootItem.lootTableItem(shard)
                .when(fromTheWorld)
                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)))
                .apply(ApplyBonusCount.addOreBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE))));
        var grownShards = applyExplosionDecay(bundle, LootItem.lootTableItem(shard)
                .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(size.worth()))));
        LootPoolEntryContainer.Builder<?> entry = AlternativesEntry.alternatives(worldShards, grownShards);
        add(bundle, createSilkTouchDispatchTable(bundle, entry).apply(CopyCrystalHabitFunction.copy()));
    }

    private void dropMetalFamily(Block block, Block cut, Block stairs, Block slab, Block wall)
    {
        this.dropSelf(block);
        this.dropSelf(cut);
        this.dropSelf(stairs);
        this.add(slab, this::createSlabItemTable);
        this.dropSelf(wall);
    }
}
