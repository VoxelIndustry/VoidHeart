package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent;

import static net.minecraft.client.data.models.BlockModelGenerators.condition;
import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The stained glass, drawn by {@code .claude/tools/stained_glass.lua}. Each window is one picture in one texture, and each of its blocks a pane showing its
 * share of it from both sides, with a lead bar along whatever of the window's edge it has. In hand the window is that whole picture in small.
 */
final class StainedGlassModels
{
    private static final String WINDOWS = MODID + ":block/stained_glass/";
    /** The bar round a window, wide on its face and through it, in pixels. */
    private static final float BAR = 1, BAR_FRONT = 9, BAR_BACK = 7;

    private StainedGlassModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        generator.createTrivialCube(StainedGlassContent.LEADED_GLASS);
        pane(generator);
        for (var glass : StainedGlass.ALL)
            window(generator, glass);
    }

    private static void window(BlockModelGenerators generator, StainedGlass glass)
    {
        var block = StainedGlassContent.window(glass);
        var dispatch = PropertyDispatch.initial(block.tileProperty()).generate(tile ->
        {
            var id = ModelLocationUtils.getModelLocation(block, "_" + tile);
            generator.modelOutput.accept(id, () -> tile(glass, tile));
            return plainVariant(id);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING_ALT));
        var item = ModelLocationUtils.getModelLocation(block.asItem());
        generator.modelOutput.accept(item, () -> item(glass));
        generator.registerSimpleItemModel(block.asItem(), item);
    }

    /** One block of a window, facing south before it is turned. */
    private static JsonObject tile(StainedGlass glass, int tile)
    {
        int column = glass.column(tile), row = glass.row(tile);
        float u0 = 16F * column / glass.width(), u1 = 16F * (column + 1) / glass.width();
        float v0 = 16F * (glass.height() - 1 - row) / glass.height(), v1 = 16F * (glass.height() - row) / glass.height();
        var elements = new JsonArray();
        elements.add(picture(0, 0, 16, 16, 8, 8, u0, v0, u1, v1));
        boolean left = !glass.holds(tile, -1, 0), right = !glass.holds(tile, 1, 0);
        if (left)
            elements.add(bar(0, 0, BAR, 16));
        if (right)
            elements.add(bar(16 - BAR, 0, 16, 16));
        // The bars along the top and bottom stop at those up the sides, so no two share a face
        float from = left ? BAR : 0, to = right ? 16 - BAR : 16;
        if (!glass.holds(tile, 0, -1))
            elements.add(bar(from, 0, to, BAR));
        if (!glass.holds(tile, 0, 1))
            elements.add(bar(from, 16 - BAR, to, 16));
        var model = model(glass, elements);
        model.addProperty("ambientocclusion", false);
        return model;
    }

    private static JsonObject item(StainedGlass glass)
    {
        float scale = 16F / Math.max(glass.width(), glass.height());
        float x0 = 8 - glass.width() * scale / 2, y0 = 8 - glass.height() * scale / 2;
        var elements = new JsonArray();
        var picture = picture(x0, y0, 16 - x0, 16 - y0, 7.75F, 8.25F, 0, 0, 16, 16);
        var faces = picture.getAsJsonObject("faces");
        for (var side : new String[] { "east", "west", "up", "down" })
            faces.add(side, face("#came", 0, 0, 1, 1));
        elements.add(picture);
        var model = model(glass, elements);
        model.addProperty("gui_light", "front");
        var display = new JsonObject();
        display.add("ground", transform(0, 0, 0, 0, 2, 0, 0.5F));
        display.add("head", transform(0, 180, 0, 0, 13, 7, 1));
        display.add("thirdperson_righthand", transform(0, 0, 0, 0, 3, 1, 0.55F));
        display.add("firstperson_righthand", transform(0, -90, 25, 1.13F, 3.2F, 1.13F, 0.45F));
        display.add("fixed", transform(0, 180, 0, 0, 0, 0, 1));
        model.add("display", display);
        return model;
    }

    private static JsonObject model(StainedGlass glass, JsonArray elements)
    {
        var textures = new JsonObject();
        textures.addProperty("window", WINDOWS + glass.id());
        textures.addProperty("came", WINDOWS + "came");
        textures.addProperty("particle", WINDOWS + glass.id());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** A sheet showing the same place of the picture from before and behind. */
    private static JsonObject picture(float x0, float y0, float x1, float y1, float z0, float z1, float u0, float v0, float u1, float v1)
    {
        var faces = new JsonObject();
        faces.add("south", face("#window", u0, v0, u1, v1));
        faces.add("north", face("#window", u1, v0, u0, v1));
        return element(x0, y0, z0, x1, y1, z1, faces);
    }

    private static JsonObject bar(float x0, float y0, float x1, float y1)
    {
        var faces = new JsonObject();
        for (var side : new String[] { "north", "south" })
            faces.add(side, face("#came", x0, 16 - y1, x1, 16 - y0));
        for (var side : new String[] { "east", "west" })
            faces.add(side, face("#came", BAR_BACK, 16 - y1, BAR_FRONT, 16 - y0));
        for (var side : new String[] { "up", "down" })
            faces.add(side, face("#came", x0, BAR_BACK, x1, BAR_FRONT));
        return element(x0, y0, BAR_BACK, x1, y1, BAR_FRONT, faces);
    }

    private static JsonObject element(float x0, float y0, float z0, float x1, float y1, float z1, JsonObject faces)
    {
        var element = new JsonObject();
        element.add("from", array(x0, y0, z0));
        element.add("to", array(x1, y1, z1));
        // Lit alike whichever way it faces, as light comes through it rather than off it
        element.addProperty("shade", false);
        element.add("faces", faces);
        return element;
    }

    private static JsonObject face(String texture, float u0, float v0, float u1, float v1)
    {
        var face = new JsonObject();
        face.addProperty("texture", texture);
        face.add("uv", array(u0, v0, u1, v1));
        return face;
    }

    private static JsonObject transform(float rx, float ry, float rz, float x, float y, float z, float scale)
    {
        var transform = new JsonObject();
        transform.add("rotation", array(rx, ry, rz));
        transform.add("translation", array(x, y, z));
        transform.add("scale", array(scale, scale, scale));
        return transform;
    }

    private static JsonArray array(float... values)
    {
        var array = new JsonArray();
        for (float value : values)
            array.add(value);
        return array;
    }

    /** A pane of leaded glass, laid as vanilla's stained panes are. */
    private static void pane(BlockModelGenerators generator)
    {
        var glass = StainedGlassContent.LEADED_GLASS;
        var pane = StainedGlassContent.LEADED_GLASS_PANE;
        var mapping = TextureMapping.pane(glass, pane).forceAllTranslucent();
        var post = plainVariant(ModelTemplates.STAINED_GLASS_PANE_POST.create(pane, mapping, generator.modelOutput));
        var side = plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE.create(pane, mapping, generator.modelOutput));
        var sideAlt = plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE_ALT.create(pane, mapping, generator.modelOutput));
        var noSide = plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE.create(pane, mapping, generator.modelOutput));
        var noSideAlt = plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE_ALT.create(pane, mapping, generator.modelOutput));
        generator.registerSimpleItemModel(pane.asItem(), generator.createFlatItemModelWithBlockTexture(pane.asItem(), glass));
        generator.blockStateOutput.accept(MultiPartGenerator.multiPart(pane)
                .with(post)
                .with(condition().term(BlockStateProperties.NORTH, true), side)
                .with(condition().term(BlockStateProperties.EAST, true), side.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.SOUTH, true), sideAlt)
                .with(condition().term(BlockStateProperties.WEST, true), sideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.NORTH, false), noSide)
                .with(condition().term(BlockStateProperties.EAST, false), noSideAlt)
                .with(condition().term(BlockStateProperties.SOUTH, false), noSideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(condition().term(BlockStateProperties.WEST, false), noSide.with(BlockModelGenerators.Y_ROT_270)));
    }
}
