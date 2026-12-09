package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadPlateBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.EnumMap;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Daedalus's bulkheads, drawn by {@code .claude/tools/bulkhead_textures.lua}: the geared lintel, whose lamp burns, dims and goes dark with its
 * phase on both faces of the doorway and along its slot, and the plate it lets down, a slab across the way through.
 */
final class BulkheadModels
{
    private static final String BLOCKS = MODID + ":block/";

    private BulkheadModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        lintel(generator);
        plate(generator);
    }

    /** Facing north, its gears show on its north and south faces, the ways through the doorway, and the plate's slot runs across its bottom. */
    private static void lintel(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.BULKHEAD_LINTEL;
        var models = new EnumMap<BulkheadLintelBlock.Phase, Identifier>(BulkheadLintelBlock.Phase.class);
        for (var lamp : new String[] { "lit", "dim", "dark" })
        {
            var id = ModelLocationUtils.getModelLocation(block, lamp.equals("lit") ? "" : "_" + lamp);
            generator.modelOutput.accept(id, () ->
            {
                var textures = new JsonObject();
                textures.addProperty("particle", BLOCKS + "bulkhead_lintel_side");
                textures.addProperty("front", BLOCKS + "bulkhead_lintel_front_" + lamp);
                textures.addProperty("side", BLOCKS + "bulkhead_lintel_side");
                textures.addProperty("bottom", BLOCKS + "bulkhead_lintel_bottom_" + lamp);
                var faces = new JsonObject();
                faces.add("north", face("#front", "north"));
                faces.add("south", face("#front", "south"));
                faces.add("east", face("#side", "east"));
                faces.add("west", face("#side", "west"));
                faces.add("up", face("#side", "up"));
                faces.add("down", face("#bottom", "down"));
                var elements = new JsonArray();
                elements.add(element(0, 0, 0, 16, 16, 16, faces));
                return model(textures, elements);
            });
            switch (lamp)
            {
                case "lit" -> models.put(BulkheadLintelBlock.Phase.OPEN, id);
                case "dim" -> models.put(BulkheadLintelBlock.Phase.WARNING, id);
                default ->
                {
                    models.put(BulkheadLintelBlock.Phase.MOVING, id);
                    models.put(BulkheadLintelBlock.Phase.SHUT, id);
                }
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BulkheadLintelBlock.PHASE).generate(phase -> plainVariant(models.get(phase))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, models.get(BulkheadLintelBlock.Phase.OPEN));
    }

    /** Half a block thick across the way through, its banded face to both sides; across X it is the same turned a quarter. */
    private static void plate(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.BULKHEAD_PLATE;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "bulkhead_plate");
            textures.addProperty("plate", BLOCKS + "bulkhead_plate");
            textures.addProperty("edge", BLOCKS + "bulkhead_plate_edge");
            var faces = new JsonObject();
            faces.add("north", uv("#plate", 0, 0, 16, 16, null));
            faces.add("south", uv("#plate", 0, 0, 16, 16, null));
            faces.add("east", uv("#edge", 4, 0, 12, 16, "east"));
            faces.add("west", uv("#edge", 4, 0, 12, 16, "west"));
            // The edge is drawn as a standing strip, so it is turned a quarter to lie along the top and bottom
            faces.add("up", turned(uv("#edge", 4, 0, 12, 16, "up")));
            faces.add("down", turned(uv("#edge", 4, 0, 12, 16, "down")));
            var elements = new JsonArray();
            elements.add(element(0, 0, 4, 16, 16, 12, faces));
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BulkheadPlateBlock.AXIS).generate(axis ->
                        axis == Direction.Axis.Z ? plainVariant(id) : plainVariant(id).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(block, id);
    }

    private static JsonObject element(int x0, int y0, int z0, int x1, int y1, int z1, JsonObject faces)
    {
        var element = new JsonObject();
        element.add("from", array(x0, y0, z0));
        element.add("to", array(x1, y1, z1));
        element.add("faces", faces);
        return element;
    }

    private static JsonObject face(String texture, String cullface)
    {
        var face = new JsonObject();
        face.addProperty("texture", texture);
        face.addProperty("cullface", cullface);
        return face;
    }

    private static JsonObject uv(String texture, int u0, int v0, int u1, int v1, String cullface)
    {
        var face = new JsonObject();
        face.add("uv", array(u0, v0, u1, v1));
        face.addProperty("texture", texture);
        if (cullface != null)
            face.addProperty("cullface", cullface);
        return face;
    }

    private static JsonObject turned(JsonObject face)
    {
        face.addProperty("rotation", 90);
        return face;
    }

    private static JsonObject model(JsonObject textures, JsonArray elements)
    {
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray array(int... values)
    {
        var array = new JsonArray();
        for (int value : values)
            array.add(value);
        return array;
    }
}
