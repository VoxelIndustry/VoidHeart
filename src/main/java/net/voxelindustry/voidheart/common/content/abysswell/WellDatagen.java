package net.voxelindustry.voidheart.common.content.abysswell;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Abyss Well, called through EnergyDatagen by each provider. Rerun runDatagen after changing it or {@link WellGeometry}, whose
 * boxes each formed block's model is written from, facing north; the blockstate turns it.
 */
public final class WellDatagen
{
    /** Light the throat's glint gives itself in the model, so it shows in the dark. */
    private static final int GLINT_EMISSION = 12;

    private WellDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        part(generators, WellContent.ABYSSAL_PANE, "abyssal_pane", WellLayout.PANES);
        part(generators, WellContent.WELL_STAY, "well_stay", WellLayout.STAYS);
        part(generators, WellContent.WELL_CASING, "well_casing", WellLayout.CASINGS);
        part(generators, WellContent.WELL_THROAT, "well_throat", 1);

        var heart = WellContent.WELL_HEART;
        var cube = ModelTemplates.CUBE_ORIENTABLE.create(heart, new TextureMapping()
                .put(net.minecraft.client.data.models.model.TextureSlot.FRONT, texture("well_heart"))
                .put(net.minecraft.client.data.models.model.TextureSlot.SIDE, texture("well_casing"))
                .put(net.minecraft.client.data.models.model.TextureSlot.TOP, texture("well_casing")), generators.modelOutput);
        var dispatch = PropertyDispatch.initial(WellHeartBlock.FACING);
        for (var facing : Direction.Plane.HORIZONTAL)
            dispatch.select(facing, turned(cube, facing));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(heart).with(dispatch));
    }

    private static Material texture(String path)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + path));
    }

    /** A block of the well: a plain cube while loose, and its piece turned to the well's facing once it forms. */
    private static void part(BlockModelGenerators generators, Block block, String texture, int spots)
    {
        var part = (WellPartBlock) block;
        var loose = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(texture(texture)), generators.modelOutput);
        var dispatch = PropertyDispatch.initial(part.spot(), WellPartBlock.FACING);
        for (var facing : Direction.Plane.HORIZONTAL)
            dispatch.select(0, facing, plainVariant(loose));
        for (int spot = 1; spot <= spots; spot++)
        {
            int at = spot;
            var model = ModelLocationUtils.getModelLocation(block, "_" + spot);
            generators.modelOutput.accept(model, () -> model(WellGeometry.piece(part.kind(), at)));
            for (var facing : Direction.Plane.HORIZONTAL)
                dispatch.select(spot, facing, turned(model, facing));
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
    }

    private static MultiVariant turned(Identifier model, Direction facing)
    {
        return switch (WellLayout.turns(facing))
        {
            case 1 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_90);
            case 2 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_180);
            case 3 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_270);
            default -> plainVariant(model);
        };
    }

    /**
     * A model of boxes in the well's materials, each with the faces it shows and the UVs vanilla gives a box from its place in the block. No face is
     * culled: the pieces meet inside what they form, where a neighbour's shape would cull a face its model doesn't cover.
     */
    public static JsonObject model(List<WellGeometry.Box> boxes)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/well_casing");
        textures.addProperty("casing", MODID + ":block/well_shell");
        textures.addProperty("stay", MODID + ":block/well_brace");
        textures.addProperty("glass", MODID + ":block/well_dark");
        textures.addProperty("metal", MODID + ":block/well_inlay");
        textures.addProperty("glint", MODID + ":block/well_glint");

        var elements = new JsonArray();
        for (var box : boxes)
        {
            if (box.faces().isEmpty())
                continue;
            var element = new JsonObject();
            element.add("from", vector(box.x0(), box.y0(), box.z0()));
            element.add("to", vector(box.x1(), box.y1(), box.z1()));
            if (box.skin() == WellGeometry.Skin.GLINT)
                element.addProperty("light_emission", GLINT_EMISSION);
            var faces = new JsonObject();
            for (var face : box.faces())
            {
                var json = new JsonObject();
                json.addProperty("texture", "#" + box.skin().key());
                faces.add(face.getSerializedName(), json);
            }
            element.add("faces", faces);
            elements.add(element);
        }

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray vector(int... values)
    {
        var array = new JsonArray();
        for (var value : values)
            array.add(value);
        return array;
    }

    /**
     * The Shores' glass, dressed voidstone and Ascended Orichalcum, and at its heart the shard of what it looks for, raised at the altar. Nothing else is
     * made round a warp shard, so the altar knows the heart by it.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var provider = recipes.provider();
        var output = recipes.output();
        var voidstone = VoidHeartBlocks.VOIDSTONE_POLISHED;
        var glass = ShoresContent.TIDE_GLASS;
        var metal = VoidHeartItems.ASCENDED_ORICHALCUM_INGOT;

        provider.shaped(RecipeCategory.MISC, WellContent.ABYSSAL_PANE, 3)
                .pattern("BTB").pattern("TBT").pattern("BTB")
                .define('B', ShoresContent.BLACK_GLASS)
                .define('T', glass)
                .unlockedBy(provider.getHasName(glass), provider.has(glass))
                .save(output);
        provider.shaped(RecipeCategory.MISC, WellContent.WELL_CASING, 4)
                .pattern("VVV").pattern("VTV").pattern("VVV")
                .define('V', voidstone)
                .define('T', glass)
                .unlockedBy(provider.getHasName(glass), provider.has(glass))
                .save(output);
        provider.shaped(RecipeCategory.MISC, WellContent.WELL_STAY, 4)
                .pattern("V V").pattern("VOV").pattern("V V")
                .define('V', voidstone)
                .define('O', metal)
                .unlockedBy(provider.getHasName(metal), provider.has(metal))
                .save(output);
        provider.shaped(RecipeCategory.MISC, WellContent.WELL_THROAT)
                .pattern("VOV").pattern("VRV").pattern("VTV")
                .define('V', voidstone)
                .define('O', metal)
                .define('R', VoidHeartBlocks.RAVENOUS_RELAY)
                .define('T', glass)
                .unlockedBy(provider.getHasName(metal), provider.has(metal))
                .save(output);
        recipes.altar("well_heart", WellContent.WELL_HEART, VoidHeartItems.WARP_SHARD,
                metal, metal, glass, glass, VoidHeartItems.BLACK_BLOOD, VoidHeartItems.BLACK_BLOOD, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(WellContent.ABYSSAL_PANE);
        loot.dropSelf(WellContent.WELL_STAY);
        loot.dropSelf(WellContent.WELL_CASING);
        loot.dropSelf(WellContent.WELL_THROAT);
        loot.dropSelf(WellContent.WELL_HEART);
    }
}
