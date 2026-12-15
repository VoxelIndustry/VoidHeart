package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorLayout.Slit;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;
import net.voxelindustry.voidheart.data.energy.EnergyTags;

import static net.minecraft.client.data.models.BlockModelGenerators.plainModel;
import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for W10 Contravoid reactor, called through EnergyDatagen by each provider. Rerun runDatagen after changing it.
 * The core's cage and the containment's four slit models are hand-written in assets/voidheart/models/block, since they are open.
 */
public final class ContravoidReactorDatagen
{
    private ContravoidReactorDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE,
                plainVariant(model("block/contravoid_reactor_core"))));

        var top = texture("reactor_containment_top");
        var containment = ModelTemplates.CUBE_BOTTOM_TOP.create(ContravoidReactorContent.REACTOR_CONTAINMENT, new TextureMapping()
                .put(TextureSlot.SIDE, texture("reactor_containment"))
                .put(TextureSlot.TOP, top)
                .put(TextureSlot.BOTTOM, top), generators.modelOutput);
        var slits = PropertyDispatch.initial(ReactorContainmentBlock.SLIT);
        for (var slit : Slit.values())
            slits = slits.select(slit, plainVariant(slit == Slit.NONE ? containment : model("block/reactor_containment_slit_" + slit.getSerializedName())));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(ContravoidReactorContent.REACTOR_CONTAINMENT).with(slits));

        var intake = ModelTemplates.CUBE_BOTTOM_TOP.create(ContravoidReactorContent.REACTOR_INTAKE, new TextureMapping()
                .put(TextureSlot.SIDE, texture("reactor_intake"))
                .put(TextureSlot.TOP, top)
                .put(TextureSlot.BOTTOM, top), generators.modelOutput);
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ContravoidReactorContent.REACTOR_INTAKE, plainVariant(intake)));

        woundFire(generators);
    }

    /**
     * The wildfire is laid out as vanilla fire is, on the floor or clinging to what it burns, in the wisps' green flames.
     */
    private static void woundFire(BlockModelGenerators generators)
    {
        var block = ContravoidReactorContent.WOUND_FIRE;
        var fire0 = new TextureMapping().put(TextureSlot.FIRE, texture("funerary_fire_0"));
        var fire1 = new TextureMapping().put(TextureSlot.FIRE, texture("funerary_fire_1"));
        var output = generators.modelOutput;
        var floor = BlockModelGenerators.variants(
                plainModel(ModelTemplates.FIRE_FLOOR.create(ModelLocationUtils.getModelLocation(block, "_floor0"), fire0, output)),
                plainModel(ModelTemplates.FIRE_FLOOR.create(ModelLocationUtils.getModelLocation(block, "_floor1"), fire1, output)));
        var side = BlockModelGenerators.variants(
                plainModel(ModelTemplates.FIRE_SIDE.create(ModelLocationUtils.getModelLocation(block, "_side0"), fire0, output)),
                plainModel(ModelTemplates.FIRE_SIDE.create(ModelLocationUtils.getModelLocation(block, "_side1"), fire1, output)),
                plainModel(ModelTemplates.FIRE_SIDE_ALT.create(ModelLocationUtils.getModelLocation(block, "_side_alt0"), fire0, output)),
                plainModel(ModelTemplates.FIRE_SIDE_ALT.create(ModelLocationUtils.getModelLocation(block, "_side_alt1"), fire1, output)));
        var up = BlockModelGenerators.variants(
                plainModel(ModelTemplates.FIRE_UP.create(ModelLocationUtils.getModelLocation(block, "_up0"), fire0, output)),
                plainModel(ModelTemplates.FIRE_UP.create(ModelLocationUtils.getModelLocation(block, "_up1"), fire1, output)),
                plainModel(ModelTemplates.FIRE_UP_ALT.create(ModelLocationUtils.getModelLocation(block, "_up_alt0"), fire0, output)),
                plainModel(ModelTemplates.FIRE_UP_ALT.create(ModelLocationUtils.getModelLocation(block, "_up_alt1"), fire1, output)));
        var noSides = BlockModelGenerators.condition()
                .term(BlockStateProperties.NORTH, false)
                .term(BlockStateProperties.EAST, false)
                .term(BlockStateProperties.SOUTH, false)
                .term(BlockStateProperties.WEST, false)
                .term(BlockStateProperties.UP, false);
        generators.blockStateOutput.accept(MultiPartGenerator.multiPart(block)
                .with(noSides, floor)
                .with(BlockModelGenerators.or(BlockModelGenerators.condition().term(BlockStateProperties.NORTH, true), noSides), side)
                .with(BlockModelGenerators.or(BlockModelGenerators.condition().term(BlockStateProperties.EAST, true), noSides), side.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.or(BlockModelGenerators.condition().term(BlockStateProperties.SOUTH, true), noSides), side.with(BlockModelGenerators.Y_ROT_180))
                .with(BlockModelGenerators.or(BlockModelGenerators.condition().term(BlockStateProperties.WEST, true), noSides), side.with(BlockModelGenerators.Y_ROT_270))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.UP, true), up));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.itemModelOutput.accept(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.asItem(), ItemModelUtils.plainModel(model("block/contravoid_reactor_core")));
        generators.itemModelOutput.accept(ContravoidReactorContent.REACTOR_CONTAINMENT.asItem(), ItemModelUtils.plainModel(model("block/reactor_containment")));
        generators.itemModelOutput.accept(ContravoidReactorContent.REACTOR_INTAKE.asItem(), ItemModelUtils.plainModel(model("block/reactor_intake")));
        generators.itemModelOutput.accept(ContravoidReactorContent.WOUND_FIRE.asItem(),
                ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(ContravoidReactorContent.WOUND_FIRE.asItem(),
                        TextureMapping.layer0(texture("funerary_fire_0")), generators.modelOutput)));
    }

    /**
     * The core is an altar recipe around a large azurium bundle, so a reactor costs more than a row of engines. The containment comes eight at a time
     * from voidstone, obsidian and a Void-Hardened Plate, the intakes from plated voidstone around an ender shard.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var provider = recipes.provider();
        var output = recipes.output();
        var voidstone = VoidHeartBlocks.VOIDSTONE_POLISHED;
        var plate = VoidHeartItems.VOID_HARDENED_PLATE;

        provider.shaped(RecipeCategory.MISC, ContravoidReactorContent.REACTOR_CONTAINMENT, 8)
                .pattern("VVV").pattern("OPO").pattern("VVV")
                .define('V', voidstone)
                .define('P', plate)
                .define('O', net.minecraft.world.level.block.Blocks.OBSIDIAN)
                .unlockedBy(provider.getHasName(plate), provider.has(plate))
                .save(output);

        provider.shaped(RecipeCategory.MISC, ContravoidReactorContent.REACTOR_INTAKE)
                .pattern("VPV").pattern("VEV").pattern("VPV")
                .define('V', voidstone)
                .define('P', plate)
                .define('E', VoidHeartItems.ENDER_SHARD)
                .unlockedBy(provider.getHasName(plate), provider.has(plate))
                .save(output);

        recipes.altar("contravoid_reactor_core", ContravoidReactorContent.CONTRAVOID_REACTOR_CORE, VoidHeartItems.RAVENOUS_GOLD_INGOT,
                VoidHeartBlocks.LARGE_AZURIUM_BUNDLE, plate, plate,
                VoidHeartItems.ENDER_SHARD, VoidHeartItems.ENDER_SHARD,
                VoidHeartItems.RUBRUM_SHARD, VoidHeartItems.AZURIUM_SHARD);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE);
        loot.dropSelf(ContravoidReactorContent.REACTOR_CONTAINMENT);
        // The intake's getDrops keeps its fuel on the item, this table stands for the plain drop
        loot.dropSelf(ContravoidReactorContent.REACTOR_INTAKE);
        loot.add(ContravoidReactorContent.WOUND_FIRE, LootTable.lootTable());
    }

    public static void tags(EnergyTags tags)
    {
        // Fire to the game: punched out, drowned and walked through as fire is
        tags.builder(BlockTags.FIRE).add(ContravoidReactorContent.WOUND_FIRE.builtInRegistryHolder().key());
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name));
    }

    private static Identifier model(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
