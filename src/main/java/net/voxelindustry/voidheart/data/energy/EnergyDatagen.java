package net.voxelindustry.voidheart.data.energy;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.crystal.CrystalDatagen;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorDatagen;
import net.voxelindustry.voidheart.common.content.hoard.HoardDatagen;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerDatagen;
import net.voxelindustry.voidheart.common.content.works.WorksDatagen;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleDatagen;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.engine.RavenousEngineDatagen;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerDatagen;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceDatagen;
import net.voxelindustry.voidheart.common.energy.pearl.PearlDatagen;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidDatagen;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridDatagen;
import net.voxelindustry.voidheart.common.energy.ley.LeyStoneDatagen;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorDatagen;
import net.voxelindustry.voidheart.common.energy.siphon.DeepSiphonDatagen;
import net.voxelindustry.voidheart.common.energy.spike.LeySpikeDatagen;
import net.voxelindustry.voidheart.common.energy.storage.RubrumDatagen;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureDatagen;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The datagen providers each make one call here, which hands off to every package's datagen class.
 */
public final class EnergyDatagen
{
    private EnergyDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        placeholderCube(generators, CreativeEnergyContent.CREATIVE_VOID_WELL, "voidstone_chiseled");
        placeholderColumn(generators, CreativeEnergyContent.CREATIVE_LEY_STONE, "ley_anchor_side_active", "ley_anchor_top_active");

        VoidGridDatagen.blockModels(generators);
        RubrumDatagen.blockModels(generators);
        LeyStoneDatagen.blockModels(generators);
        RavenousEngineDatagen.blockModels(generators);
        LeySpikeDatagen.blockModels(generators);
        VoidFissureDatagen.blockModels(generators);
        ContravoidReactorDatagen.blockModels(generators);
        DeepSiphonDatagen.blockModels(generators);
        TwinVentricleDatagen.blockModels(generators);
        VoidArmorDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionDatagen.blockModels(generators);
        GnawerDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.energy.fold.FoldDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonDatagen.blockModels(generators);
        VoidFurnaceDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.energy.distil.DistilDatagen.blockModels(generators);
        PearlDatagen.blockModels(generators);
        CrystalDatagen.blockModels(generators);
        HoardDatagen.blockModels(generators);
        WorksDatagen.blockModels(generators);
        TrawlerDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.creation.CreationDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.abysswell.WellDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.altar.ring.RingDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.conquest.factory.FactoryDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.conquest.muster.MusterDatagen.blockModels(generators);
        net.voxelindustry.voidheart.common.content.conquest.portal.GateDatagen.blockModels(generators);
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        VoidGridDatagen.itemModels(generators);
        RubrumDatagen.itemModels(generators);
        LeyStoneDatagen.itemModels(generators);
        RavenousEngineDatagen.itemModels(generators);
        LeySpikeDatagen.itemModels(generators);
        VoidFissureDatagen.itemModels(generators);
        ContravoidReactorDatagen.itemModels(generators);
        DeepSiphonDatagen.itemModels(generators);
        TwinVentricleDatagen.itemModels(generators);
        VoidArmorDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionDatagen.itemModels(generators);
        WorksDatagen.itemModels(generators);
        TrawlerDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.content.creation.CreationDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryDatagen.itemModels(generators);
        GnawerDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.energy.fold.FoldDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonDatagen.itemModels(generators);
        VoidFurnaceDatagen.itemModels(generators);
        net.voxelindustry.voidheart.common.energy.distil.DistilDatagen.itemModels(generators);
        PearlDatagen.itemModels(generators);
        SuperfluidDatagen.itemModels(generators);
    }

    public static void recipes(EnergyRecipes recipes)
    {
        VoidGridDatagen.recipes(recipes);
        RubrumDatagen.recipes(recipes);
        LeyStoneDatagen.recipes(recipes);
        RavenousEngineDatagen.recipes(recipes);
        LeySpikeDatagen.recipes(recipes);
        VoidFissureDatagen.recipes(recipes);
        ContravoidReactorDatagen.recipes(recipes);
        DeepSiphonDatagen.recipes(recipes);
        TwinVentricleDatagen.recipes(recipes);
        GnawerDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.energy.fold.FoldDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonDatagen.recipes(recipes);
        VoidFurnaceDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.energy.distil.DistilDatagen.recipes(recipes);
        PearlDatagen.recipes(recipes);
        SuperfluidDatagen.recipes(recipes);
        CrystalDatagen.recipes(recipes);
        HoardDatagen.recipes(recipes);
        WorksDatagen.recipes(recipes);
        TrawlerDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.content.creation.CreationDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.content.abysswell.WellDatagen.recipes(recipes);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryDatagen.recipes(recipes);
    }

    /**
     * The creative test blocks have no table, since they never drop.
     */
    public static void loot(BlockLootSubProvider loot)
    {
        VoidGridDatagen.loot(loot);
        RubrumDatagen.loot(loot);
        LeyStoneDatagen.loot(loot);
        RavenousEngineDatagen.loot(loot);
        LeySpikeDatagen.loot(loot);
        VoidFissureDatagen.loot(loot);
        ContravoidReactorDatagen.loot(loot);
        DeepSiphonDatagen.loot(loot);
        TwinVentricleDatagen.loot(loot);
        VoidArmorDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.conquest.factory.FactoryDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.conquest.muster.MusterDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.conquest.portal.GateDatagen.loot(loot);
        GnawerDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonDatagen.loot(loot);
        net.voxelindustry.voidheart.common.energy.fold.FoldDatagen.loot(loot);
        net.voxelindustry.voidheart.common.invasion.cannon.CannonDatagen.loot(loot);
        VoidFurnaceDatagen.loot(loot);
        net.voxelindustry.voidheart.common.energy.distil.DistilDatagen.loot(loot);
        PearlDatagen.loot(loot);
        CrystalDatagen.loot(loot);
        HoardDatagen.loot(loot);
        WorksDatagen.loot(loot);
        TrawlerDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.creation.CreationDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.abysswell.WellDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryDatagen.loot(loot);
        net.voxelindustry.voidheart.common.content.altar.ring.RingDatagen.loot(loot);
    }

    public static void tags(EnergyTags tags)
    {
        VoidGridDatagen.tags(tags);
        RubrumDatagen.tags(tags);
        LeyStoneDatagen.tags(tags);
        RavenousEngineDatagen.tags(tags);
        LeySpikeDatagen.tags(tags);
        VoidFissureDatagen.tags(tags);
        ContravoidReactorDatagen.tags(tags);
        DeepSiphonDatagen.tags(tags);
        GnawerDatagen.tags(tags);
        PearlDatagen.tags(tags);
    }

    /**
     * A cube wearing an existing block texture, until the package draws its own.
     */
    public static void placeholderCube(BlockModelGenerators generators, Block block, String texture)
    {
        var model = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(blockTexture(texture)), generators.modelOutput);
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
    }

    public static void placeholderColumn(BlockModelGenerators generators, Block block, String side, String end)
    {
        var model = ModelTemplates.CUBE_COLUMN.create(block, TextureMapping.column(blockTexture(side), blockTexture(end)), generators.modelOutput);
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
    }

    /**
     * A flat item wearing an existing item texture, until the package draws its own.
     */
    public static void placeholderItem(ItemModelGenerators generators, Item item, String texture)
    {
        var model = ModelTemplates.FLAT_ITEM.create(ModelLocationUtils.getModelLocation(item),
                TextureMapping.layer0(new Material(Identifier.fromNamespaceAndPath(MODID, "item/" + texture))), generators.modelOutput);
        generators.itemModelOutput.accept(item, ItemModelUtils.plainModel(model));
    }

    private static Material blockTexture(String texture)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + texture));
    }
}
