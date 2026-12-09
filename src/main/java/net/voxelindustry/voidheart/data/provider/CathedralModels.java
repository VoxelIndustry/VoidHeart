package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.cathedral.CathedralContent;
import net.voxelindustry.voidheart.common.content.cathedral.CenserBlock;
import net.voxelindustry.voidheart.common.content.cathedral.VotiveRackBlock;

import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Cathedral's hazards, drawn by {@code .claude/tools/cathedral_textures.lua}: a censer's anchor boss and the censer its renderer swings, a broken
 * lancet's pane standing across its block, and a rack of votive candles.
 */
final class CathedralModels
{
    private static final String BLOCKS = MODID + ":block/";
    private static final String[] SIDES = { "north", "south", "east", "west", "up", "down" };

    private CathedralModels()
    {
    }

    /** One box and the texture each side shows, given as north, south, east, west, up, down. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, String... textures)
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        censer(generator);
        brokenLancet(generator);
        votiveRack(generator);
    }

    private static void censer(BlockModelGenerators generator)
    {
        var block = CathedralContent.CENSER;
        var anchor = ModelLocationUtils.getModelLocation(block);
        var censer = ModelLocationUtils.getModelLocation(block, "_swinging");
        generator.modelOutput.accept(anchor, () -> model("censer_anchor", true,
                List.of(new Box(0, 0, 0, 16, 16, 16, "censer_anchor", "censer_anchor", "censer_anchor", "censer_anchor", "censer_anchor", "censer_anchor_bottom"))));
        // Centred in its block, so the renderer hangs it by its middle
        generator.modelOutput.accept(censer, () -> model("censer", false, List.of(
                new Box(5, 4, 5, 11, 12, 11, "censer", "censer", "censer", "censer", "censer_top", "censer_top"),
                new Box(6.5F, 12, 6.5F, 9.5F, 13, 9.5F, "censer_top", "censer_top", "censer_top", "censer_top", "censer_top", "censer_top"),
                new Box(6, 3, 6, 10, 4, 10, "censer_top", "censer_top", "censer_top", "censer_top", "censer_top", "censer_top"))));
        var dispatch = PropertyDispatch.initial(CenserBlock.FACING, CenserBlock.PART);
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            dispatch.select(facing, CenserBlock.Part.ANCHOR, plainVariant(anchor));
            dispatch.select(facing, CenserBlock.Part.CENSER, plainVariant(censer));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, anchor);
    }

    private static void brokenLancet(BlockModelGenerators generator)
    {
        var block = CathedralContent.BROKEN_LANCET;
        var id = ModelLocationUtils.getModelLocation(block);
        // The pane stands across the block, facing south before it is turned
        generator.modelOutput.accept(id, () -> model("broken_lancet", false,
                List.of(new Box(0, 0, 7, 16, 16, 9, "broken_lancet", "broken_lancet", "broken_lancet", "broken_lancet", "broken_lancet", "broken_lancet"))));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    private static void votiveRack(BlockModelGenerators generator)
    {
        var block = CathedralContent.VOTIVE_RACK;
        var id = ModelLocationUtils.getModelLocation(block);
        String iron = "votive_rack", wax = "votive_candle";
        // Two tiers of three candles on an iron tray on four short legs; the wicks match VotiveRackBlock's flames
        var boxes = new java.util.ArrayList<>(List.of(
                new Box(2, 4, 4, 14, 5, 12, iron, iron, iron, iron, iron, iron),
                new Box(2, 0, 4, 3, 4, 5, iron, iron, iron, iron, iron, iron),
                new Box(13, 0, 4, 14, 4, 5, iron, iron, iron, iron, iron, iron),
                new Box(2, 0, 11, 3, 4, 12, iron, iron, iron, iron, iron, iron),
                new Box(13, 0, 11, 14, 4, 12, iron, iron, iron, iron, iron, iron),
                new Box(2, 5, 4, 14, 6, 5, iron, iron, iron, iron, iron, iron)));
        float[][] wicks = { { 4, 8, 6 }, { 7, 9, 6 }, { 10, 8, 6 }, { 5.5F, 7, 9.5F }, { 8.5F, 8, 9.5F }, { 11.5F, 7, 9.5F } };
        for (var wick : wicks)
            boxes.add(new Box(wick[0] - 1, 5, wick[2] - 1, wick[0] + 1, wick[1], wick[2] + 1, wax, wax, wax, wax, wax, wax));
        generator.modelOutput.accept(id, () -> model(iron, false, boxes));
        var dispatch = PropertyDispatch.initial(VotiveRackBlock.LIT);
        dispatch.select(true, plainVariant(id));
        dispatch.select(false, plainVariant(id));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * A model of boxes, each side showing its texture where the box stands in the block. Only a whole block's faces cull against neighbours, since a
     * part's face never covers its neighbour's.
     */
    private static JsonObject model(String particle, boolean whole, List<Box> boxes)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", BLOCKS + particle);
        var elements = new JsonArray();
        for (var box : boxes)
        {
            var faces = new JsonObject();
            for (int side = 0; side < SIDES.length; side++)
            {
                var name = box.textures()[side];
                textures.addProperty(name, BLOCKS + name);
                var face = new JsonObject();
                face.addProperty("texture", "#" + name);
                if (whole)
                    face.addProperty("cullface", SIDES[side]);
                faces.add(SIDES[side], face);
            }
            var element = new JsonObject();
            element.add("from", array(box.x0(), box.y0(), box.z0()));
            element.add("to", array(box.x1(), box.y1(), box.z1()));
            element.add("faces", faces);
            elements.add(element);
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray array(float... values)
    {
        var array = new JsonArray();
        for (float value : values)
            array.add(value);
        return array;
    }
}
