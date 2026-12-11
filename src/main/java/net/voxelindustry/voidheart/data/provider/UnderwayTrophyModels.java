package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.voxelindustry.voidheart.common.content.underway.MarshalLampBlock;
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
        marshalLamp(generator);
        gunlayerRangefinder(generator);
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
            elements.add(element(6, 2, 6, 10, 5, 10, boxFaces("#whistle", new int[] { 0, 7, 4, 10 }, new int[] { 12, 0, 16, 4 })));
            elements.add(element(7, 5, 7, 9, 8, 9, boxFaces("#whistle", new int[] { 4, 7, 6, 10 }, new int[] { 12, 4, 14, 6 })));
            elements.add(element(5, 8, 5, 11, 15, 11, boxFaces("#whistle", new int[] { 0, 0, 6, 7 }, new int[] { 6, 0, 12, 6 })));
            elements.add(element(6, 15, 6, 10, 16, 10, boxFaces("#whistle", new int[] { 6, 6, 10, 7 }, new int[] { 0, 10, 4, 14 })));
            // The lever reaches out of the valve towards the north, the way the block faces when unturned
            elements.add(element(7, 4, 2, 8, 5, 6, boxFaces("#whistle", new int[] { 6, 7, 10, 8 }, new int[] { 14, 4, 15, 5 })));
            var model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            model.add("textures", textures);
            model.add("elements", elements);
            return model;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * The Marshal's lamp, drawn by {@code .claude/tools/marshal_textures.lua}: an iron lamp under a brass hood on a post and a voidstone foot, its lens
     * looking the way it was set down behind two shutters. Lit, its shutters stand open on its lens, which shines; dark, they are shut.
     */
    private static void marshalLamp(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.MARSHAL_LAMP;
        var dark = ModelLocationUtils.getModelLocation(block);
        var lit = ModelLocationUtils.getModelLocation(block, "_lit");
        generator.modelOutput.accept(dark, () -> marshalLampModel(false));
        generator.modelOutput.accept(lit, () -> marshalLampModel(true));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(BlockModelGenerators.createBooleanModelDispatch(MarshalLampBlock.LIT, plainVariant(lit), plainVariant(dark)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, dark);
    }

    private static JsonObject marshalLampModel(boolean lit)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", BLOCKS + "marshal_lamp");
        textures.addProperty("lamp", BLOCKS + "marshal_lamp");
        textures.addProperty("foot", BLOCKS + "voidstone_polished");
        var elements = new JsonArray();
        elements.add(element(4, 0, 4, 12, 2, 12, allFaces("#foot")));
        elements.add(element(7, 2, 7, 9, 5, 9, boxFaces("#lamp", new int[] { 12, 0, 14, 3 }, new int[] { 14, 0, 16, 2 })));
        elements.add(element(5, 5, 5, 11, 11, 11, boxFaces("#lamp", new int[] { 0, 0, 6, 6 }, new int[] { 6, 0, 12, 6 })));
        elements.add(element(4.5, 11, 4.5, 11.5, 12, 11.5, boxFaces("#lamp", new int[] { 0, 10, 7, 11 }, new int[] { 8, 9, 15, 16 })));
        // Its lens stands out of the lamp's north face, the way the block faces when unturned
        var lens = element(6, 6, 4.5, 10, 10, 5, boxFaces("#lamp", lit ? new int[] { 4, 6, 8, 10 } : new int[] { 0, 6, 4, 10 }, new int[] { 8, 8, 13, 9 }));
        if (lit)
            lens.addProperty("light_emission", MarshalLampBlock.LIGHT);
        elements.add(lens);
        int[] face = { 8, 6, 13, 8 };
        int[] edge = { 8, 8, 13, 9 };
        int[] end = { 13, 6, 14, 8 };
        for (int slat = 0; slat < 2; slat++)
        {
            double middle = 7 + 2 * slat;
            if (lit)
                // Open, each shutter turned flat across the lens
                elements.add(element(5.5, middle - 0.25, 2.5, 10.5, middle + 0.25, 4.5, faces("#lamp", edge, face, end)));
            else
                elements.add(element(5.5, middle - 1, 3.5, 10.5, middle + 1, 4, faces("#lamp", face, edge, end)));
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * The Gunlayer's rangefinder, drawn by {@code .claude/tools/gunlayer_textures.lua}: a voidstone foot, an iron post and a brass swivel. Its collar and
     * lenses turn toward the nearest player, so the block's own model leaves them out and {@code GunlayerRangefinderRender} draws them; the item's model
     * has them, facing north, from the same patches.
     */
    private static void gunlayerRangefinder(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.GUNLAYER_RANGEFINDER;
        var id = ModelLocationUtils.getModelLocation(block);
        var item = ModelLocationUtils.getModelLocation(block, "_item");
        generator.modelOutput.accept(id, () -> gunlayerRangefinderModel(false));
        generator.modelOutput.accept(item, () -> gunlayerRangefinderModel(true));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, item);
    }

    private static JsonObject gunlayerRangefinderModel(boolean withHead)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", BLOCKS + "gunlayer_rangefinder");
        textures.addProperty("rangefinder", BLOCKS + "gunlayer_rangefinder");
        textures.addProperty("foot", BLOCKS + "voidstone_polished");
        var elements = new JsonArray();
        elements.add(element(4, 0, 4, 12, 2, 12, allFaces("#foot")));
        elements.add(element(7, 2, 7, 9, 9, 9, boxFaces("#rangefinder", new int[] { 8, 7, 10, 14 }, new int[] { 10, 7, 12, 9 })));
        // The swivel stops a hair short of the collar the renderer turns over it
        elements.add(element(5.5, 9, 5.5, 10.5, 9.9, 10.5, boxFaces("#rangefinder", new int[] { 0, 11, 5, 12 }, new int[] { 11, 11, 16, 16 })));
        if (withHead)
        {
            // As GunlayerRangefinderRender has them, facing north: the collar round the turning point, the lenses before it
            elements.add(element(6, 10, 6.5, 10, 14, 9.5, sides("#rangefinder", new int[] { 3, 3, 7, 7 }, new int[] { 10, 3, 14, 7 }, new int[] { 0, 3, 3, 7 }, new int[] { 3, 0, 7, 3 })));
            for (int i = 0; i < 3; i++)
            {
                double middle = 8 - 2.1 - i * 1.2;
                elements.add(element(6.5, 10.5, middle - 0.5, 9.5, 13.5, middle + 0.5,
                        sides("#rangefinder", new int[] { 1, 8, 4, 11 }, new int[] { 5, 8, 8, 11 }, new int[] { 0, 8, 1, 11 }, new int[] { 1, 7, 4, 8 })));
            }
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** Every face of a box: its north and south each from their own patch, its east and west from one, its top and bottom from another. */
    private static JsonObject sides(String texture, int[] north, int[] south, int[] eastWest, int[] upDown)
    {
        var faces = new JsonObject();
        faces.add("north", uv(texture, north));
        faces.add("south", uv(texture, south));
        faces.add("east", uv(texture, eastWest));
        faces.add("west", uv(texture, eastWest));
        faces.add("up", uv(texture, upDown));
        faces.add("down", uv(texture, upDown));
        return faces;
    }

    /** Every face of a box, its north and south from one patch, its top and bottom from another and its east and west from a third. */
    private static JsonObject faces(String texture, int[] northSouth, int[] upDown, int[] eastWest)
    {
        var faces = new JsonObject();
        faces.add("north", uv(texture, northSouth));
        faces.add("south", uv(texture, northSouth));
        faces.add("up", uv(texture, upDown));
        faces.add("down", uv(texture, upDown));
        faces.add("east", uv(texture, eastWest));
        faces.add("west", uv(texture, eastWest));
        return faces;
    }

    private static JsonObject element(double x0, double y0, double z0, double x1, double y1, double z1, JsonObject faces)
    {
        var element = new JsonObject();
        element.add("from", array(x0, y0, z0));
        element.add("to", array(x1, y1, z1));
        element.add("faces", faces);
        return element;
    }

    /** Every face of a box from one texture, its four sides sharing one patch and its top and bottom another. */
    private static JsonObject boxFaces(String texture, int[] side, int[] end)
    {
        var faces = new JsonObject();
        for (var name : new String[] { "north", "south", "east", "west" })
            faces.add(name, uv(texture, side));
        faces.add("up", uv(texture, end));
        faces.add("down", uv(texture, end));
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

    private static JsonObject uv(String texture, int[] patch)
    {
        var face = new JsonObject();
        face.add("uv", array(patch));
        face.addProperty("texture", texture);
        return face;
    }

    private static JsonArray array(double... values)
    {
        var array = new JsonArray();
        // Whole numbers written whole, as the hand-written models have them
        for (double value : values)
        {
            if (value == Math.rint(value))
                array.add((int) value);
            else
                array.add(value);
        }
        return array;
    }

    private static JsonArray array(int... values)
    {
        var array = new JsonArray();
        for (int value : values)
            array.add(value);
        return array;
    }
}
