package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.render.fold.ReverseFieldFoldItemRender;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Reverse Field Fold, called through EnergyDatagen by each provider. Rerun runDatagen after changing it. Its foot's block model
 * is hand-written in assets/voidheart/models; the globe over it is drawn by its renderer, and on the item by {@link ReverseFieldFoldItemRender}.
 */
public final class FoldDatagen
{
    private FoldDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(FoldContent.REVERSE_FIELD_FOLD, plainVariant(model())));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.itemModelOutput.accept(FoldContent.REVERSE_FIELD_FOLD.asItem(), ItemModelUtils.composite(
                ItemModelUtils.plainModel(model()),
                ItemModelUtils.specialModel(model(), new ReverseFieldFoldItemRender.Unbaked())));
    }

    /**
     * An azurium bundle closed in glass round a memoriam that remembers where to send what it carries, on the Underway's steel, with a brimming
     * tesseract's superfluid to carry it there, which goes nowhere and so goes anywhere.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        recipes.altarWith("reverse_field_fold", FoldContent.REVERSE_FIELD_FOLD, VoidHeartBlocks.SMALL_AZURIUM_BUNDLE, TesseractItem.full(),
                Items.GLASS, Items.GLASS, VoidHeartBlocks.MEDIUM_MEMORIAM_BUNDLE, VoidHeartItems.MEMORIAM_SHARD,
                VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.AZURIUM_SHARD);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(FoldContent.REVERSE_FIELD_FOLD);
    }

    private static Identifier model()
    {
        return Identifier.fromNamespaceAndPath(MODID, "block/reverse_field_fold");
    }
}
