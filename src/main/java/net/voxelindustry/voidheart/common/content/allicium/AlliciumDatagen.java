package net.voxelindustry.voidheart.common.content.allicium;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;

import java.util.Optional;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Allicium's models and drops.
 */
public final class AlliciumDatagen
{
    /** Four planes glowing faintly through their own translucent texture: allicium/models/block/allicium_cross.json, written by hand. */
    private static final ModelTemplate CROSS = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/allicium_cross")), Optional.empty(),
            TextureSlot.CROSS);

    private AlliciumDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        for (var bundle : AlliciumContent.bundles())
        {
            var model = plainVariant(CROSS.create(bundle, TextureMapping.cross(bundle), generators.modelOutput));
            generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(bundle, model).with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
            generators.registerSimpleFlatItemModel(bundle);
        }
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.generateFlatItem(AlliciumContent.ALLICIUM_SHARD, ModelTemplates.FLAT_ITEM);
    }

    /**
     * A bundle never comes away whole, whatever the tool: always its worth in shards, so fortune and silk touch change nothing.
     */
    public static void loot(BlockLootSubProvider loot)
    {
        for (var size : BundleSize.values())
        {
            var bundle = AlliciumContent.bundle(size);
            loot.add(bundle, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                    net.minecraft.world.level.storage.loot.LootPool.lootPool()
                            .setRolls(ContextIntProviders.exactly(1))
                            .add(LootItem.lootTableItem(AlliciumContent.ALLICIUM_SHARD)
                                    .apply(SetItemCountFunction.setCount(ContextIntProviders.exactly(size.worth()))))
                            .when(net.minecraft.world.level.storage.loot.predicates.ExplosionCondition.survivesExplosion())));
        }
    }
}
