package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.BrittleGlassStage;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedGlassBlock;
import net.voxelindustry.voidheart.common.content.glassed.ShadowedSandstoneBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Glassed Wastes, drawn by {@code .claude/tools/glassed_textures.lua}. Surfaces with several drawings take one at random by weight,
 * so no wall repeats.
 */
final class GlassedModels
{
    /** The shadow figures in the order of {@link ShadowedSandstoneBlock#POSE}. */
    private static final String[] POSES = { "walk", "reach", "sit", "pair", "kneel", "raised" };
    /** How often a tile shows the crazing the heat left, against its plain glaze. */
    private static final int PLAIN_TILE_WEIGHT = 3;
    private static final int CRAZED_TILE_WEIGHT = 1;
    /** A mending plate's thickness, in pixels under the top of the cell, matching {@link BrittleGlassBlock}'s plate shape. */
    private static final int PLATE_THICKNESS = 2;
    /** Each mound's tiers, as from and to corners in pixels, widest first, so it rises as a heap and not a slab. */
    private static final int[][][] MOUND_TIERS = {
            { { 3, 0, 3, 13, 1, 13 }, { 5, 1, 5, 11, 2, 11 } },
            { { 2, 0, 2, 14, 2, 14 }, { 4, 2, 4, 12, 3, 12 } },
            { { 0, 0, 0, 16, 2, 16 }, { 2, 2, 2, 14, 3, 14 }, { 4, 3, 4, 12, 4, 12 } },
    };

    private GlassedModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        bricks(generator);
        generator.createTrivialCube(VoidHeartBlocks.CUT_SUN_SANDSTONE);
        generator.createTrivialCube(VoidHeartBlocks.CARVED_SUN_SANDSTONE);
        generator.createTrivialCube(VoidHeartBlocks.SANDFALL_SOURCE);
        generator.createTrivialCube(VoidHeartBlocks.SINKING_SAND);

        var glassed = VoidHeartBlocks.GLASSED_SANDSTONE;
        var glassedModel = ModelTemplates.CUBE_BOTTOM_TOP.create(glassed, new TextureMapping()
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(glassed))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(glassed, "_top"))
                .put(TextureSlot.BOTTOM, TextureMapping.getBlockTexture(VoidHeartBlocks.SUN_SANDSTONE)), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(glassed, plainVariant(glassedModel)));

        varied(generator, VoidHeartBlocks.TURQUOISE_TILE, new String[] { "", "_crazed" }, PLAIN_TILE_WEIGHT, CRAZED_TILE_WEIGHT);
        varied(generator, VoidHeartBlocks.LAPIS_TILE, new String[] { "", "_crazed" }, PLAIN_TILE_WEIGHT, CRAZED_TILE_WEIGHT);
        varied(generator, VoidHeartBlocks.FUSED_GLASS, new String[] { "", "_1" }, 1, 1);
        varied(generator, VoidHeartBlocks.VOID_SAND, new String[] { "", "_1" }, 1, 1);

        shadowedSandstone(generator);
        shadowedGlass(generator);
        brittleGlass(generator);
        crabMound(generator);
    }

    /** Bricks in three drawings, and their stairs, slab and wall in the first, as a slab's cut face can't show which drawing it came from. */
    private static void bricks(BlockModelGenerators generator)
    {
        var bricks = VoidHeartBlocks.SUN_SANDSTONE_BRICKS;
        var full = varied(generator, bricks, new String[] { "", "_1", "_2" }, 4, 3, 2);
        var texture = TextureMapping.getBlockTexture(bricks);
        var faces = new TextureMapping().put(TextureSlot.SIDE, texture).put(TextureSlot.TOP, texture).put(TextureSlot.BOTTOM, texture);

        var stairs = VoidHeartBlocks.SUN_SANDSTONE_BRICK_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), plainVariant(straight),
                plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var slab = VoidHeartBlocks.SUN_SANDSTONE_BRICK_SLAB;
        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(bottom),
                plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);

        var wall = VoidHeartBlocks.SUN_SANDSTONE_BRICK_WALL;
        var wallFaces = new TextureMapping().put(TextureSlot.WALL, texture);
        generator.blockStateOutput.accept(BlockModelGenerators.createWall(wall,
                plainVariant(ModelTemplates.WALL_POST.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_LOW_SIDE.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_TALL_SIDE.create(wall, wallFaces, generator.modelOutput))));
        generator.registerSimpleItemModel(wall, ModelTemplates.WALL_INVENTORY.create(wall, wallFaces, generator.modelOutput));
    }

    /** Bleached stone with a figure's half on its front, turned to the face it was set against. */
    private static void shadowedSandstone(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.SHADOWED_SANDSTONE;
        var stone = TextureMapping.getBlockTexture(block);
        var dispatch = PropertyDispatch.initial(ShadowedSandstoneBlock.HALF, ShadowedSandstoneBlock.POSE).generate((half, pose) ->
        {
            var name = POSES[pose] + "_" + (half == DoubleBlockHalf.LOWER ? "lower" : "upper");
            var textures = new TextureMapping().put(TextureSlot.FRONT, texture("shadow_" + name)).put(TextureSlot.SIDE, stone).put(TextureSlot.TOP, stone);
            return plainVariant(ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, "_" + name, textures, generator.modelOutput));
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, Identifier.fromNamespaceAndPath(MODID, "block/shadowed_sandstone_walk_lower"));
    }

    private static void shadowedGlass(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.SHADOWED_GLASS;
        var dispatch = PropertyDispatch.initial(ShadowedGlassBlock.SMEAR).generate(smear ->
                plainVariant(ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + smear, TextureMapping.cube(TextureMapping.getBlockTexture(block, "_" + smear)),
                        generator.modelOutput)));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, Identifier.fromNamespaceAndPath(MODID, "block/shadowed_glass_0"));
    }

    /**
     * Whole, then three drawings of cracks, then nothing at all once broken, then a thin plate across the top of the cell whose hole shrinks as it
     * mends.
     */
    private static void brittleGlass(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.BRITTLE_GLASS;
        var whole = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(block), generator.modelOutput);
        var broken = ModelTemplates.PARTICLE_ONLY.createWithSuffix(block, "_broken", TextureMapping.particle(block), generator.modelOutput);
        var models = new MultiVariant[BrittleGlassStage.values().length];
        for (var stage : BrittleGlassStage.values())
        {
            models[stage.ordinal()] = switch (stage)
            {
                case WHOLE -> plainVariant(whole);
                case BROKEN -> plainVariant(broken);
                case CRACKED_1, CRACKED_2, CRACKED_3 ->
                {
                    var suffix = "_crack_" + stage.ordinal();
                    yield plainVariant(ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix, TextureMapping.cube(TextureMapping.getBlockTexture(block, suffix)),
                            generator.modelOutput));
                }
                case MENDING_1, MENDING_2, MENDING_3 ->
                {
                    var suffix = "_mend_" + (stage.ordinal() - BrittleGlassStage.BROKEN.ordinal());
                    var id = Identifier.fromNamespaceAndPath(MODID, "block/brittle_glass" + suffix);
                    generator.modelOutput.accept(id, () -> plate("brittle_glass" + suffix));
                    yield plainVariant(id);
                }
            };
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BrittleGlassBlock.STAGE).generate(stage -> models[stage])));
        generator.registerSimpleItemModel(block, whole);
    }

    /** A plate laid across the top of the cell, its faces cut from the drawing where they lie in it. */
    private static JsonObject plate(String texture)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/" + texture);
        textures.addProperty("plate", MODID + ":block/" + texture);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        var elements = new JsonArray();
        elements.add(box(0, 16 - PLATE_THICKNESS, 0, 16, 16, 16, "#plate", false));
        model.add("elements", elements);
        return model;
    }

    /** Heaped tiers of void sand by size; the claws that twitch in it are drawn by its renderer. Waking changes nothing on the mound itself. */
    private static void crabMound(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.CRAB_MOUND;
        var models = new Identifier[MOUND_TIERS.length];
        for (int size = 0; size < MOUND_TIERS.length; size++)
        {
            int tiers = size;
            models[size] = Identifier.fromNamespaceAndPath(MODID, "block/crab_mound_" + size);
            generator.modelOutput.accept(models[size], () -> mound(MOUND_TIERS[tiers]));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(CrabMoundBlock.SIZE, CrabMoundBlock.WAKING).generate((size, waking) -> plainVariant(models[size]))));
        generator.registerSimpleItemModel(block, models[1]);
    }

    private static JsonObject mound(int[][] tiers)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/crab_mound");
        textures.addProperty("sand", MODID + ":block/crab_mound");
        var elements = new JsonArray();
        for (int tier = 0; tier < tiers.length; tier++)
        {
            int[] box = tiers[tier];
            // A tier's underside lies on the one below it, so only the lowest needs one
            elements.add(box(box[0], box[1], box[2], box[3], box[4], box[5], "#sand", tier > 0));
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** A box whose faces take their pixels from where they lie in the block, so a pixel stays a sixteenth of a block. */
    private static JsonObject box(int x0, int y0, int z0, int x1, int y1, int z1, String texture, boolean skipBottom)
    {
        var faces = new JsonObject();
        faces.add("up", face(texture, x0, z0, x1, z1));
        if (!skipBottom)
            faces.add("down", face(texture, x0, 16 - z1, x1, 16 - z0));
        faces.add("north", face(texture, 16 - x1, 16 - y1, 16 - x0, 16 - y0));
        faces.add("south", face(texture, x0, 16 - y1, x1, 16 - y0));
        faces.add("west", face(texture, z0, 16 - y1, z1, 16 - y0));
        faces.add("east", face(texture, 16 - z1, 16 - y1, 16 - z0, 16 - y0));
        var element = new JsonObject();
        element.add("from", vector(x0, y0, z0));
        element.add("to", vector(x1, y1, z1));
        element.add("faces", faces);
        return element;
    }

    private static JsonObject face(String texture, int u0, int v0, int u1, int v1)
    {
        var face = new JsonObject();
        var uv = new JsonArray();
        uv.add(u0);
        uv.add(v0);
        uv.add(u1);
        uv.add(v1);
        face.add("uv", uv);
        face.addProperty("texture", texture);
        return face;
    }

    private static JsonArray vector(int x, int y, int z)
    {
        var vector = new JsonArray();
        vector.add(x);
        vector.add(y);
        vector.add(z);
        return vector;
    }

    /** A cube in one of its drawings at random by weight, showing the first in hand. Returns all of them, for a slab's double. */
    private static MultiVariant varied(BlockModelGenerators generator, Block block, String[] suffixes, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < suffixes.length; index++)
        {
            var suffix = suffixes[index];
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix, TextureMapping.cube(TextureMapping.getBlockTexture(block, suffix)), generator.modelOutput);
            if (first == null)
                first = model;
            variants.add(new Weighted<>(new Variant(model), weights[index]));
        }
        var multi = new MultiVariant(WeightedList.of(variants));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, multi));
        generator.registerSimpleItemModel(block, first);
        return multi;
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.parse(MODID + ":block/" + name));
    }
}
