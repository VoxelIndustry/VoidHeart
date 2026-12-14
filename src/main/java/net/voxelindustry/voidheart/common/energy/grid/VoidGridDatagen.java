package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;
import net.voxelindustry.voidheart.data.energy.EnergyTags;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;

/**
 * Datagen hand-off for W1 Void grid, called through EnergyDatagen by each provider. Rerun runDatagen after changing it.
 */
public final class VoidGridDatagen
{
    private VoidGridDatagen()
    {
    }

    /**
     * The models, shut and open, are hand-written in assets/voidheart/models/block, since its claws reach into the block above. A hanging pylon turns it upside down.
     */
    public static void blockModels(BlockModelGenerators generators)
    {
        var model = plainVariant(ModelLocationUtils.getModelLocation(VoidGridContent.AZURIUM_PYLON));
        // Its claws splay open while a redstone signal holds it out of the grid
        var open = plainVariant(ModelLocationUtils.getModelLocation(VoidGridContent.AZURIUM_PYLON, "_open"));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(VoidGridContent.AZURIUM_PYLON)
                .with(PropertyDispatch.initial(AzuriumPylonBlock.HANGING, AzuriumPylonBlock.POWERED)
                        .select(false, false, model)
                        .select(true, false, model.with(BlockModelGenerators.X_ROT_180))
                        .select(false, true, open)
                        .select(true, true, open.with(BlockModelGenerators.X_ROT_180))));

        // On vanilla's lantern templates, with a flat item like a lantern's
        generators.createLantern(VoidGridContent.AZURIUM_LANTERN);
    }

    public static void itemModels(ItemModelGenerators generators)
    {
    }

    /**
     * The stem is a voidstone pillar, the claws ravenous gold, and azurium shards tune it to the bundle it will hold.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        recipes.altar("azurium_pylon", VoidGridContent.AZURIUM_PYLON, VoidHeartBlocks.VOIDSTONE_PILLAR,
                VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD,
                VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                VoidHeartItems.ENDER_SHARD);

        // Cheap on purpose: a lantern's ravenous gold around one azurium shard. Research gates it through its id, which matches the block
        var provider = recipes.provider();
        provider.shaped(RecipeCategory.DECORATIONS, VoidGridContent.AZURIUM_LANTERN)
                .pattern("NNN").pattern("NAN").pattern("NNN")
                .define('N', VoidHeartItems.RAVENOUS_GOLD_NUGGET)
                .define('A', VoidHeartItems.AZURIUM_SHARD)
                .unlockedBy(provider.getHasName(VoidHeartItems.AZURIUM_SHARD), provider.has(VoidHeartItems.AZURIUM_SHARD))
                .save(recipes.output());
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(VoidGridContent.AZURIUM_PYLON);
        loot.dropSelf(VoidGridContent.AZURIUM_LANTERN);
    }

    public static void tags(EnergyTags tags)
    {
    }
}
