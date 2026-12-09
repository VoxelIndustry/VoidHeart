package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.palace.PalaceContent;
import net.voxelindustry.voidheart.common.content.palace.PortcullisBlock;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Palace's traps, drawn by {@code .claude/tools/palace_textures.lua}: the seamed sandstone over the floor's own sides, the portcullis housing in cut
 * Ravenous Gold with its slot, and the gate's bars.
 */
final class PalaceModels
{
    private static final String BLOCKS = MODID + ":block/";
    private static final String GOLD = BLOCKS + "cut_ravenous_gold";

    private PalaceModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        seamedSandstone(generator);
        housing(generator);
        portcullis(generator);
    }

    /** Its top is the floor's with a seam round it; its sides and bottom are the cut sandstone it lies among. */
    private static void seamedSandstone(BlockModelGenerators generator)
    {
        var block = PalaceContent.TRAP_TILE;
        var textures = new TextureMapping()
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(block))
                .put(TextureSlot.SIDE, new Material(Identifier.withDefaultNamespace("block/cut_sandstone")))
                .put(TextureSlot.BOTTOM, new Material(Identifier.withDefaultNamespace("block/sandstone_top")));
        var model = ModelTemplates.CUBE_BOTTOM_TOP.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    /** Facing north, the slot shows on its north and south faces, the ways through the doorway, and runs across its bottom. */
    private static void housing(BlockModelGenerators generator)
    {
        var block = PalaceContent.PORTCULLIS_HOUSING;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", GOLD);
            textures.addProperty("gold", GOLD);
            textures.addProperty("front", BLOCKS + "portcullis_housing_front");
            textures.addProperty("bottom", BLOCKS + "portcullis_housing_bottom");
            var faces = new JsonObject();
            faces.add("north", face("#front", "north"));
            faces.add("south", face("#front", "south"));
            faces.add("east", face("#gold", "east"));
            faces.add("west", face("#gold", "west"));
            faces.add("up", face("#gold", "up"));
            faces.add("down", face("#bottom", "down"));
            var element = new JsonObject();
            element.add("from", array(0, 0, 0));
            element.add("to", array(16, 16, 16));
            element.add("faces", faces);
            var elements = new JsonArray();
            elements.add(element);
            return model("minecraft:block/block", textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * Three gilt bars to a block, standing across the way through, with a crossbar through them; across Z it is the same turned a quarter.
     */
    private static void portcullis(BlockModelGenerators generator)
    {
        var block = PalaceContent.PORTCULLIS;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", GOLD);
            textures.addProperty("gold", GOLD);
            var elements = new JsonArray();
            // Bars thin along X, the way through, spread along Z
            for (int z : new int[] { 1, 7, 13 })
                elements.add(box(7, 0, z, 9, 16, z + 2));
            elements.add(box(6, 6, 0, 10, 8, 16));
            return model("minecraft:block/block", textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(PortcullisBlock.AXIS).generate(axis ->
                        axis == Direction.Axis.X ? plainVariant(id) : plainVariant(id).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(block, id);
    }

    private static JsonObject box(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        var faces = new JsonObject();
        for (var side : new String[] { "north", "south", "east", "west", "up", "down" })
        {
            var face = new JsonObject();
            face.addProperty("texture", "#gold");
            faces.add(side, face);
        }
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

    private static JsonObject model(String parent, JsonObject textures, JsonArray elements)
    {
        var model = new JsonObject();
        model.addProperty("parent", parent);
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
