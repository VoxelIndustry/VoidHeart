package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Contravoid Pylon, called through EnergyDatagen by each provider. Rerun runDatagen after changing it. Its block models are
 * hand-written in assets/voidheart/models: the foot and sleeve placed, under the legs and crystal its renderer draws, and the whole of it folded up
 * for the item.
 */
public final class PylonDatagen
{
    private PylonDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(PylonContent.CONTRAVOID_PYLON, plainVariant(model())));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.itemModelOutput.accept(PylonContent.CONTRAVOID_PYLON.asItem(), ItemModelUtils.plainModel(Identifier.fromNamespaceAndPath(MODID, "block/contravoid_pylon_folded")));
    }

    /**
     * An Azurium Pylon recast round amethyst in the Underway's steel, and amethyst blocks broken back into shards for it.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        recipes.altar("contravoid_pylon", PylonContent.CONTRAVOID_PYLON, VoidGridContent.AZURIUM_PYLON,
                Items.AMETHYST_BLOCK, Items.AMETHYST_BLOCK, Items.AMETHYST_SHARD, Items.AMETHYST_SHARD,
                VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD);

        var provider = recipes.provider();
        provider.shapeless(RecipeCategory.MISC, Items.AMETHYST_SHARD, 4)
                .requires(Items.AMETHYST_BLOCK)
                .unlockedBy(provider.getHasName(Items.AMETHYST_BLOCK), provider.has(Items.AMETHYST_BLOCK))
                .save(recipes.output(), MODID + ":amethyst_shard_from_block");
    }

    /** Only folding gives it back, but a table stands for the block itself. */
    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(PylonContent.CONTRAVOID_PYLON);
    }

    private static Identifier model()
    {
        return Identifier.fromNamespaceAndPath(MODID, "block/contravoid_pylon");
    }
}
