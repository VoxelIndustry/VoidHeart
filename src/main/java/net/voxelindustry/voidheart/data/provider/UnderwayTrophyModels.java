package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The trophies the Underway's head units drop, each a small piece of the machine on a voidstone foot. */
final class UnderwayTrophyModels
{
    private static final String BLOCKS = MODID + ":block/";

    private UnderwayTrophyModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        stokerWhistle(generator);
    }

    /**
     * The Stoker's whistle, drawn by {@code .claude/tools/stoker_textures.lua}: a brass bell with its dark mouth round its foot, over an iron valve whose
     * lever points the way it was set down. Powered or not, it looks the same; only its steam tells.
     */
    private static void stokerWhistle(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.STOKER_WHISTLE;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "stoker_whistle");
            textures.addProperty("whistle", BLOCKS + "stoker_whistle");
            textures.addProperty("foot", BLOCKS + "voidstone_polished");
            var elements = new JsonArray();
            elements.add(element(4, 0, 4, 12, 2, 12, allFaces("#foot")));
            elements.add(element(6, 2, 6, 10, 5, 10, boxFaces(new int[] { 0, 7, 4, 10 }, new int[] { 12, 0, 16, 4 })));
            elements.add(element(7, 5, 7, 9, 8, 9, boxFaces(new int[] { 4, 7, 6, 10 }, new int[] { 12, 4, 14, 6 })));
            elements.add(element(5, 8, 5, 11, 15, 11, boxFaces(new int[] { 0, 0, 6, 7 }, new int[] { 6, 0, 12, 6 })));
            elements.add(element(6, 15, 6, 10, 16, 10, boxFaces(new int[] { 6, 6, 10, 7 }, new int[] { 0, 10, 4, 14 })));
            // The lever reaches out of the valve towards the north, the way the block faces when unturned
            elements.add(element(7, 4, 2, 8, 5, 6, boxFaces(new int[] { 6, 7, 10, 8 }, new int[] { 14, 4, 15, 5 })));
            var model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            model.add("textures", textures);
            model.add("elements", elements);
            return model;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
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

    /** Every face of a box from the whistle's texture, its four sides sharing one patch and its top and bottom another. */
    private static JsonObject boxFaces(int[] side, int[] end)
    {
        var faces = new JsonObject();
        for (var name : new String[] { "north", "south", "east", "west" })
            faces.add(name, uv(side));
        faces.add("up", uv(end));
        faces.add("down", uv(end));
        return faces;
    }

    /** Every face of a box, each taking the texture where it lies in the block; the bottom is culled against the floor. */
    private static JsonObject allFaces(String texture)
    {
        var faces = new JsonObject();
        for (var side : new String[] { "north", "south", "east", "west", "up", "down" })
        {
            var face = new JsonObject();
            face.addProperty("texture", texture);
            if (side.equals("down"))
                face.addProperty("cullface", "down");
            faces.add(side, face);
        }
        return faces;
    }

    private static JsonObject uv(int[] patch)
    {
        var face = new JsonObject();
        face.add("uv", array(patch));
        face.addProperty("texture", "#whistle");
        return face;
    }

    private static JsonArray array(int... values)
    {
        var array = new JsonArray();
        for (int value : values)
            array.add(value);
        return array;
    }
}
