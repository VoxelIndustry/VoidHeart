package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Distilling Pit, called through EnergyDatagen by each provider. Rerun runDatagen after changing it. Its textures come
 * from .claude/tools/distil_textures.lua.
 */
public final class DistilDatagen
{
    private DistilDatagen()
    {
    }

    private static Material blockTexture(String texture)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + texture));
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var polished = blockTexture("voidstone_polished");
        var curb = ModelTemplates.CUBE_BOTTOM_TOP.create(DistilContent.PIT_CURB, new TextureMapping()
                .put(TextureSlot.SIDE, blockTexture("pit_curb_side"))
                .put(TextureSlot.TOP, polished)
                .put(TextureSlot.BOTTOM, polished), generators.modelOutput);
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(DistilContent.PIT_CURB, plainVariant(curb)));

        generators.createTrivialBlock(DistilContent.CONDENSING_COIL, net.minecraft.client.data.models.model.TexturedModel.CUBE);

        // Widened, the Head carries its covenant's knot below the ring on its top
        var head = ModelTemplates.CUBE_BOTTOM_TOP.create(DistilContent.PIT_HEAD, headTextures(""), generators.modelOutput);
        var widened = ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(DistilContent.PIT_HEAD, "_covenant", headTextures("_covenant"), generators.modelOutput);
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(DistilContent.PIT_HEAD)
                .with(PropertyDispatch.initial(CovenantLook.COVENANT).generate(covenant -> plainVariant(covenant ? widened : head))));

        var tap = ModelTemplates.CUBE_ORIENTABLE.create(DistilContent.PIT_TAP, new TextureMapping()
                .put(TextureSlot.FRONT, blockTexture("pit_tap_front"))
                .put(TextureSlot.SIDE, polished)
                .put(TextureSlot.TOP, polished), generators.modelOutput);
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(DistilContent.PIT_TAP, plainVariant(tap))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    private static TextureMapping headTextures(String suffix)
    {
        return new TextureMapping()
                .put(TextureSlot.SIDE, blockTexture("pit_head_side"))
                .put(TextureSlot.TOP, blockTexture("pit_head_top" + suffix))
                .put(TextureSlot.BOTTOM, blockTexture("voidstone_polished"));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        for (Block block : new Block[]{DistilContent.PIT_CURB, DistilContent.PIT_HEAD, DistilContent.CONDENSING_COIL, DistilContent.PIT_TAP})
            generators.itemModelOutput.accept(block.asItem(), ItemModelUtils.plainModel(
                    Identifier.fromNamespaceAndPath(MODID, "block/" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath())));
    }

    /**
     * The Head is raised at the altar over a brewing stand, which no other altar recipe takes; the curb, coils and taps are crafted, since a pit
     * wants many of them. Each is dear, set in Void Hardened Plate and Ravenous Gold as the reactor's shell and the pylons are, and each coil binds a
     * small azurium bundle in listless lead, so a deep pit coiled full is a real investment.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var plate = VoidHeartItems.VOID_HARDENED_PLATE;
        var gold = VoidHeartItems.RAVENOUS_GOLD_INGOT;
        recipes.altar("pit_head", DistilContent.PIT_HEAD, Items.BREWING_STAND,
                VoidHeartBlocks.MEDIUM_AZURIUM_BUNDLE, plate, plate, gold, gold,
                VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.COVETOUS_COPPER_INGOT, VoidHeartItems.ENDER_SHARD);

        var provider = recipes.provider();
        var output = recipes.output();
        var polished = VoidHeartBlocks.VOIDSTONE_POLISHED;

        provider.shaped(RecipeCategory.BUILDING_BLOCKS, DistilContent.PIT_CURB, 4)
                .pattern("VPV").pattern("VGV").pattern("VVV")
                .define('V', polished)
                .define('P', plate)
                .define('G', gold)
                .unlockedBy(provider.getHasName(DistilContent.PIT_HEAD), provider.has(DistilContent.PIT_HEAD))
                .save(output);

        provider.shaped(RecipeCategory.BUILDING_BLOCKS, DistilContent.CONDENSING_COIL)
                .pattern("VLV").pattern("VBV").pattern("VPV")
                .define('V', polished)
                .define('L', VoidHeartItems.LISTLESS_LEAD_INGOT)
                .define('P', plate)
                .define('B', VoidHeartBlocks.SMALL_AZURIUM_BUNDLE)
                .unlockedBy(provider.getHasName(DistilContent.PIT_HEAD), provider.has(DistilContent.PIT_HEAD))
                .save(output);

        provider.shaped(RecipeCategory.BUILDING_BLOCKS, DistilContent.PIT_TAP)
                .pattern("VPV").pattern("GBG").pattern("VVV")
                .define('V', polished)
                .define('P', plate)
                .define('G', gold)
                .define('B', Items.BUCKET)
                .unlockedBy(provider.getHasName(DistilContent.PIT_HEAD), provider.has(DistilContent.PIT_HEAD))
                .save(output);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        // The Head's catalyst slot drops from its tile; what the bands held is lost
        loot.dropSelf(DistilContent.PIT_CURB);
        loot.dropSelf(DistilContent.PIT_HEAD);
        loot.dropSelf(DistilContent.CONDENSING_COIL);
        loot.dropSelf(DistilContent.PIT_TAP);
    }
}
