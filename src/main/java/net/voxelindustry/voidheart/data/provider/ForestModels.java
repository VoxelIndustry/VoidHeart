package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.voxelindustry.voidheart.common.content.forest.ForestContent;
import net.voxelindustry.voidheart.common.content.forest.SnareRootBlock;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Corrupted Forest's hazards, drawn by {@code .claude/tools/forest_hazards.lua}: a pool bed with a seep in it, the tide's sheet of toxic water, a snare
 * root hanging and drawn up, and the tangle it lashes.
 */
final class ForestModels
{
    private static final String BLOCKS = MODID + ":block/";
    private static final String[] SIDES = { "north", "south", "east", "west", "up", "down" };
    /** How deep the tide stands in its block: a little short of full, as water is. */
    private static final float FLOOD_DEPTH = 13;

    private ForestModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        tideSpring(generator);
        toxicFlood(generator);
        snareRoot(generator);
        cross(generator, ForestContent.SNARE_TANGLE, "snare_tangle");
    }

    private static void tideSpring(BlockModelGenerators generator)
    {
        var block = ForestContent.TIDE_SPRING;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var model = new JsonObject();
            model.addProperty("parent", "minecraft:block/cube_bottom_top");
            var textures = new JsonObject();
            textures.addProperty("top", BLOCKS + "tide_spring_top");
            textures.addProperty("side", "minecraft:block/mud");
            textures.addProperty("bottom", "minecraft:block/mud");
            model.add("textures", textures);
            return model;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    private static void toxicFlood(BlockModelGenerators generator)
    {
        var block = ForestContent.TOXIC_FLOOD;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "toxic_flood");
            textures.addProperty("flood", BLOCKS + "toxic_flood");
            var faces = new JsonObject();
            for (var side : SIDES)
            {
                var face = new JsonObject();
                face.addProperty("texture", "#flood");
                if (!side.equals("up"))
                    face.addProperty("cullface", side);
                if (!side.equals("up") && !side.equals("down"))
                    face.add("uv", array(0, 16 - FLOOD_DEPTH, 16, 16));
                faces.add(side, face);
            }
            var element = new JsonObject();
            element.add("from", array(0, 0, 0));
            element.add("to", array(16, FLOOD_DEPTH, 16));
            element.add("faces", faces);
            var elements = new JsonArray();
            elements.add(element);
            var model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            model.addProperty("ambientocclusion", false);
            model.add("textures", textures);
            model.add("elements", elements);
            return model;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    private static void snareRoot(BlockModelGenerators generator)
    {
        var block = ForestContent.SNARE_ROOT;
        var hanging = crossModel(generator, ModelLocationUtils.getModelLocation(block), "snare_root");
        var drawn = crossModel(generator, ModelLocationUtils.getModelLocation(block, "_drawn"), "snare_root_drawn");
        var dispatch = PropertyDispatch.initial(SnareRootBlock.STAGE);
        dispatch.select(SnareRootBlock.Stage.ARMED, plainVariant(hanging));
        dispatch.select(SnareRootBlock.Stage.TWITCH, plainVariant(ModelLocationUtils.getModelLocation(block, "_twitch")));
        dispatch.select(SnareRootBlock.Stage.LASHED, plainVariant(drawn));
        dispatch.select(SnareRootBlock.Stage.DRAWN, plainVariant(drawn));
        crossModel(generator, ModelLocationUtils.getModelLocation(block, "_twitch"), "snare_root_twitch");
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, hanging);
    }

    private static void cross(BlockModelGenerators generator, net.minecraft.world.level.block.Block block, String texture)
    {
        var id = crossModel(generator, ModelLocationUtils.getModelLocation(block), texture);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    private static net.minecraft.resources.Identifier crossModel(BlockModelGenerators generator, net.minecraft.resources.Identifier id, String texture)
    {
        generator.modelOutput.accept(id, () ->
        {
            var model = new JsonObject();
            model.addProperty("parent", "minecraft:block/cross");
            var textures = new JsonObject();
            textures.addProperty("cross", BLOCKS + texture);
            model.add("textures", textures);
            return model;
        });
        return id;
    }

    private static JsonArray array(float... values)
    {
        var array = new JsonArray();
        for (float value : values)
            array.add(value);
        return array;
    }
}
