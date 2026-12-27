package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Hoard's models, recipes and loot, called from the datagen providers through EnergyDatagen.
 */
public final class HoardDatagen
{
    private HoardDatagen()
    {
    }

    private static Material blockTexture(String texture)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + texture));
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var everySide = java.util.EnumSet.allOf(net.minecraft.core.Direction.class);
        CovenantLookModels.generate(generators, HoardContent.FOLD, ModelTemplates.CUBE_ALL,
                suffix -> TextureMapping.cube(blockTexture("fold" + suffix)), suffix -> CovenantLookModels.all("fold", suffix), everySide);
        CovenantLookModels.generate(generators, HoardContent.ASPECT_FOLD, ModelTemplates.CUBE_ALL,
                suffix -> TextureMapping.cube(blockTexture("aspect_fold" + suffix)), suffix -> CovenantLookModels.all("aspect_fold", suffix), everySide);

        net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfModels.generate(generators);

        var topAndSides = java.util.EnumSet.complementOf(java.util.EnumSet.of(net.minecraft.core.Direction.DOWN));
        CovenantLookModels.generate(generators, HoardContent.HOARD_COFFER, ModelTemplates.CUBE_BOTTOM_TOP, suffix -> new TextureMapping()
                        .put(TextureSlot.SIDE, blockTexture("hoard_coffer_side" + suffix))
                        .put(TextureSlot.TOP, blockTexture("hoard_coffer_top" + suffix))
                        .put(TextureSlot.BOTTOM, blockTexture("voidstone_polished")),
                suffix -> CovenantLookModels.bottomTop("hoard_coffer_side", "hoard_coffer_top", "voidstone_polished", suffix, true), topAndSides);
    }

    /**
     * Greed keeps, so both are worked in Covetous Copper. The Fold carries through azurium, and folds a place onto the pocket through a Void Pearl.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        recipes.altar("hoard_coffer", HoardContent.HOARD_COFFER, Blocks.BARREL,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT,
                VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartItems.OBSIDIAN_SHARD, VoidHeartItems.OBSIDIAN_SHARD);
        recipes.altar("fold", HoardContent.FOLD, net.minecraft.world.item.Items.BUNDLE,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT,
                VoidHeartItems.VOID_PEARL, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD, CrystalBundles.shard(CrystalKind.AZURIUM));
        // A case for what is kept, opened onto the hoard as a Fold is
        recipes.altar("hoard_shelf", HoardContent.HOARD_SHELF, Blocks.CHISELED_BOOKSHELF,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                VoidHeartItems.ENDER_SHARD, CrystalBundles.shard(CrystalKind.AZURIUM));
        // Essence is gluttony's, so the Fold is recast in Ravenous Gold
        recipes.altar("aspect_fold", HoardContent.ASPECT_FOLD, HoardContent.FOLD,
                VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL, CrystalBundles.shard(CrystalKind.AZURIUM), CrystalBundles.shard(CrystalKind.AZURIUM));
        // A Fold sewn shut around its wearer, hemmed in the Underway's steel
        recipes.altar("hoard_bag", HoardContent.HOARD_BAG, net.minecraft.world.item.Items.LEATHER,
                HoardContent.FOLD, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD);
        // The bag lined with a Memoriam Lens, which reckons as the table it would have been set in
        recipes.altar("reckoning_bag", HoardContent.RECKONING_BAG, HoardContent.HOARD_BAG,
                net.voxelindustry.voidheart.common.content.works.WorksContent.MEMORIAM_LENS, VoidHeartItems.MEMORIAM_SHARD, VoidHeartItems.MEMORIAM_SHARD,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.VOID_PEARL);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(HoardContent.HOARD_COFFER);
        loot.dropSelf(HoardContent.FOLD);
        loot.dropSelf(HoardContent.ASPECT_FOLD);
        loot.dropSelf(HoardContent.HOARD_SHELF);
    }
}
