package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.shores.BledAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.CoursedBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleNicheBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shores' blocks. Each surface has several textures drawn by {@code .claude/tools/shores_textures.lua} or, for the pale stone,
 * {@code .claude/tools/shores_citadel.lua}, and a block takes one at random by the weights below, the same the scripts draw their samples with.
 */
final class ShoresModels
{
    private static final int RUNES         = 4;
    private static final int RUNE_EMISSION = 15;

    private ShoresModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, ShoresContent.BONE_SAND, "bone_sand", 10, 10, 3, 1);
        varied(generator, ShoresContent.BLACK_GLASS, "black_glass", 6, 6, 4, 2);
        varied(generator, ShoresContent.ASH_SOIL, "ash_soil", 10, 8, 4, 2);
        varied(generator, ShoresContent.SHORE_ROCK, "shore_rock", 8, 8, 5, 3);
        paleAshlar(generator);
        bledAshlar(generator);
        runeCutAshlar(generator);
        var flagstone = varied(generator, ShoresContent.PALE_FLAGSTONE, "pale_flagstone", 10, 8, 5, 3);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ShoresContent.CITADEL_FLAGSTONE, flagstone));
        generator.registerSimpleItemModel(ShoresContent.CITADEL_FLAGSTONE, ModelLocationUtils.getModelLocation(ShoresContent.PALE_FLAGSTONE, "_0"));
        niche(generator);
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.parse(MODID + ":block/shores/" + name));
    }

    /** Weighted cubes of the named textures, one per weight. */
    private static MultiVariant cubes(BlockModelGenerators generator, Block block, String suffix, String name, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        for (int index = 0; index < weights.length; index++)
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix + "_" + index, TextureMapping.cube(texture(name + "_" + index)), generator.modelOutput);
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        return new MultiVariant(WeightedList.of(variants));
    }

    /** Ashlar in its two courses, every other row drawn half a stone over. */
    private static void paleAshlar(BlockModelGenerators generator)
    {
        var block = ShoresContent.PALE_ASHLAR;
        var courses = new MultiVariant[2];
        for (int course = 0; course <= 1; course++)
            courses[course] = cubes(generator, block, "_c" + course, "pale_ashlar_c" + course, 10, 8, 4, 2);
        for (var target : List.of(block, ShoresContent.CITADEL_ASHLAR))
        {
            var dispatch = PropertyDispatch.initial(CoursedBlock.COURSE);
            for (int course = 0; course <= 1; course++)
                dispatch.select(course, courses[course]);
            generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(target).with(dispatch));
            generator.registerSimpleItemModel(target, ModelLocationUtils.getModelLocation(block, "_c0_0"));
        }

        var stairs = ShoresContent.PALE_ASHLAR_STAIRS;
        var stone = texture("pale_ashlar_c0_0");
        var faces = new TextureMapping().put(TextureSlot.SIDE, stone).put(TextureSlot.TOP, stone).put(TextureSlot.BOTTOM, stone);
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        var inner = ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput);
        var outer = ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput);
        for (var target : List.of(stairs, ShoresContent.CITADEL_ASHLAR_STAIRS))
        {
            generator.blockStateOutput.accept(BlockModelGenerators.createStairs(target, BlockModelGenerators.plainVariant(inner),
                    BlockModelGenerators.plainVariant(straight), BlockModelGenerators.plainVariant(outer)));
            generator.registerSimpleItemModel(target, straight);
        }
    }

    private static void bledAshlar(BlockModelGenerators generator)
    {
        var block = ShoresContent.BLED_ASHLAR;
        var runs = new MultiVariant[2];
        var ends = new MultiVariant[2];
        for (int course = 0; course <= 1; course++)
        {
            runs[course] = cubes(generator, block, "_c" + course, "bled_ashlar_c" + course, 1, 1);
            ends[course] = BlockModelGenerators.plainVariant(ModelTemplates.CUBE_ALL.createWithSuffix(block, "_end_c" + course,
                    TextureMapping.cube(texture("bled_ashlar_end_c" + course)), generator.modelOutput));
        }
        for (var target : List.of(block, ShoresContent.CITADEL_BLED_ASHLAR))
        {
            var dispatch = PropertyDispatch.initial(CoursedBlock.COURSE, BledAshlarBlock.END);
            for (int course = 0; course <= 1; course++)
            {
                dispatch.select(course, false, runs[course]);
                dispatch.select(course, true, ends[course]);
            }
            generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(target).with(dispatch));
            generator.registerSimpleItemModel(target, ModelLocationUtils.getModelLocation(block, "_c0_0"));
        }
    }

    /** A dressed face cut with a rune, and over its sides the rune's lines again, lit in full whatever the light around. */
    private static void runeCutAshlar(BlockModelGenerators generator)
    {
        var block = ShoresContent.RUNE_CUT_ASHLAR;
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < RUNES; index++)
        {
            var model = ModelLocationUtils.getModelLocation(block, "_" + index);
            int rune = index;
            generator.modelOutput.accept(model, () -> runeModel(rune));
            if (first == null)
                first = model;
            variants.add(new Weighted<>(new Variant(model), 1));
        }
        for (var target : List.of(block, ShoresContent.CITADEL_RUNE_ASHLAR))
        {
            generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(target, new MultiVariant(WeightedList.of(variants))));
            generator.registerSimpleItemModel(target, first);
        }
    }

    private static JsonObject runeModel(int rune)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/pale_rune_" + rune);
        textures.addProperty("face", MODID + ":block/shores/pale_rune_" + rune);
        textures.addProperty("end", MODID + ":block/shores/pale_ashlar_c0_0");
        textures.addProperty("glow", MODID + ":block/shores/pale_rune_glow_" + rune);

        var elements = new JsonArray();
        elements.add(cube(false));
        elements.add(cube(true));
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject cube(boolean glow)
    {
        var element = new JsonObject();
        element.add("from", vector(0, 0, 0));
        element.add("to", vector(16, 16, 16));
        if (glow)
        {
            element.addProperty("shade", false);
            element.addProperty("light_emission", RUNE_EMISSION);
        }
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            boolean side = face.getAxis().isHorizontal();
            if (glow && !side)
                continue;
            var json = new JsonObject();
            json.addProperty("texture", glow ? "#glow" : side ? "#face" : "#end");
            json.addProperty("cullface", face.getSerializedName());
            faces.add(face.getSerializedName(), json);
        }
        element.add("faces", faces);
        return element;
    }

    private static JsonArray vector(int... values)
    {
        var array = new JsonArray();
        for (int value : values)
            array.add(value);
        return array;
    }

    private static void niche(BlockModelGenerators generator)
    {
        var block = ShoresContent.PALE_NICHE;
        var end = texture("pale_ashlar_c0_0");
        var models = new java.util.EnumMap<PaleNicheBlock.Part, Identifier>(PaleNicheBlock.Part.class);
        for (var part : PaleNicheBlock.Part.values())
        {
            var name = part.getSerializedName();
            models.put(part, ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(block, "_" + name, new TextureMapping().put(TextureSlot.SIDE, texture("pale_niche_" + name))
                    .put(TextureSlot.TOP, end).put(TextureSlot.BOTTOM, end), generator.modelOutput));
        }
        for (var target : List.of(block, ShoresContent.CITADEL_NICHE))
        {
            var dispatch = PropertyDispatch.initial(PaleNicheBlock.PART);
            for (var part : PaleNicheBlock.Part.values())
                dispatch.select(part, BlockModelGenerators.plainVariant(models.get(part)));
            generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(target).with(dispatch));
            generator.registerSimpleItemModel(target, models.get(PaleNicheBlock.Part.SHAFT));
        }
    }

    private static MultiVariant varied(BlockModelGenerators generator, Block block, String name, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < weights.length; index++)
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + index,
                    TextureMapping.cube(new Material(Identifier.parse(MODID + ":block/shores/" + name + "_" + index))), generator.modelOutput);
            if (index == 0)
                first = model;
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        var multi = new MultiVariant(WeightedList.of(variants));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, multi));
        generator.registerSimpleItemModel(block, first);
        return multi;
    }
}
