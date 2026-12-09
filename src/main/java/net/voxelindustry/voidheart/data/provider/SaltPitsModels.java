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
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.saltpits.RottenTimberBlock;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;

import java.util.ArrayList;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The blocks of the Salt Pits, drawn by {@code .claude/tools/salt_pits_textures.lua}. Salt surfaces take one of several drawings at random by weight, so no
 * wall repeats, and the props are boxes whose faces take their pixels from where they lie, so a pixel stays a sixteenth of a block.
 */
final class SaltPitsModels
{
    /**
     * The tub: a bottom, four walls, an axle's two wheels a side and a heap of ore over its rim. No two boxes show a face on one plane where they overlap, or the
     * faces fight.
     */
    private static final int[][] TUB = {
            { 2, 2, 2, 14, 4, 14 },
            { 1, 3, 1, 15, 12, 2 },
            { 1, 3, 14, 15, 12, 15 },
            { 1, 3, 2, 2, 12, 14 },
            { 14, 3, 2, 15, 12, 14 },
    };
    private static final int[][] WHEELS = {
            { 0, 0, 2, 2, 4, 6 },
            { 14, 0, 2, 16, 4, 6 },
            { 0, 0, 10, 2, 4, 14 },
            { 14, 0, 10, 16, 4, 14 },
    };
    private static final int[][] HEAP = {
            { 2, 4, 2, 14, 12, 14 },
            { 3, 12, 3, 13, 13, 13 },
            { 5, 13, 5, 11, 14, 10 },
    };
    /** The wreck: the tub split open on its side, staves splayed, one wheel lying loose. */
    private static final int[][] WRECK_BOARDS = {
            { 0, 0, 1, 16, 2, 7 },
            { 1, 0, 8, 15, 3, 15 },
            { 3, 2, 2, 13, 4, 6 },
            { 2, 3, 9, 4, 9, 14 },
    };
    private static final int[][] WRECK_WHEEL = { { 10, 3, 8, 14, 5, 12 } };
    /** Spilled ore lies in low tiers, widest first. */
    private static final int[][] ORE_TIERS = {
            { 1, 0, 1, 15, 2, 15 },
            { 3, 2, 3, 13, 4, 12 },
            { 6, 4, 5, 10, 5, 9 },
    };
    /** The chandelier: a crown ring hung from a stem, salt drops under the ring and short candles of salt on it. */
    private static final int[][] CHANDELIER_STEM = { { 7, 10, 7, 9, 16, 9 } };
    private static final int[][] CHANDELIER_RING = {
            { 2, 6, 2, 14, 7, 4 },
            { 2, 6, 12, 14, 7, 14 },
            { 2, 6, 4, 4, 7, 12 },
            { 12, 6, 4, 14, 7, 12 },
            { 4, 7, 7, 12, 8, 9 },
            { 7, 7, 4, 9, 8, 7 },
            { 7, 7, 9, 9, 8, 12 },
    };
    private static final int[][] CHANDELIER_DROPS = {
            { 2, 3, 2, 4, 6, 4 },
            { 12, 3, 2, 14, 6, 4 },
            { 2, 3, 12, 4, 6, 14 },
            { 12, 3, 12, 14, 6, 14 },
            { 7, 4, 7, 9, 7, 9 },
            { 7, 8, 7, 9, 10, 9 },
    };
    private static final int[][] CHANDELIER_CANDLES = {
            { 7, 7, 2, 9, 10, 4 },
            { 7, 7, 12, 9, 10, 14 },
            { 2, 7, 7, 4, 10, 9 },
            { 12, 7, 7, 14, 10, 9 },
    };

    private SaltPitsModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, SaltPitsContent.ROCK_SALT, new String[] { "", "_1", "_2" }, 4, 3, 2);
        varied(generator, SaltPitsContent.PIT_ROCK, new String[] { "", "_1" }, 1, 1);
        varied(generator, SaltPitsContent.CUT_SALT, new String[] { "", "_1" }, 3, 1);
        varied(generator, SaltPitsContent.CARVED_SALT, new String[] { "", "_1" }, 5, 1);
        varied(generator, SaltPitsContent.SALT_GLOW, new String[] { "", "_1" }, 2, 1);
        generator.createTrivialCube(SaltPitsContent.FIREDAMP_SEEP);
        bricks(generator);

        var pillar = SaltPitsContent.SALT_PILLAR;
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(pillar,
                plainVariant(ModelTemplates.CUBE_COLUMN.create(pillar, TextureMapping.column(pillar), generator.modelOutput))));

        rottenTimber(generator);
        facingProp(generator, SaltPitsContent.ORE_CART, "ore_cart", cart());
        facingProp(generator, SaltPitsContent.CART_WRECK, "cart_wreck", wreck());
        facingProp(generator, SaltPitsContent.SPILLED_ORE, "spilled_ore", model("spilled_ore", parts(ORE_TIERS, "#ore")));
        prop(generator, SaltPitsContent.SALT_CHANDELIER, "salt_chandelier", chandelier());
    }

    /** Bricks in two drawings, and their stairs, slab and wall in the first. */
    private static void bricks(BlockModelGenerators generator)
    {
        var bricks = SaltPitsContent.SALT_BRICKS;
        var full = varied(generator, bricks, new String[] { "", "_1" }, 3, 1);
        var texture = TextureMapping.getBlockTexture(bricks);
        var faces = new TextureMapping().put(TextureSlot.SIDE, texture).put(TextureSlot.TOP, texture).put(TextureSlot.BOTTOM, texture);

        var stairs = SaltPitsContent.SALT_BRICK_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), plainVariant(straight),
                plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var slab = SaltPitsContent.SALT_BRICK_SLAB;
        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(bottom),
                plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);

        var wall = SaltPitsContent.SALT_BRICK_WALL;
        var wallFaces = new TextureMapping().put(TextureSlot.WALL, texture);
        generator.blockStateOutput.accept(BlockModelGenerators.createWall(wall,
                plainVariant(ModelTemplates.WALL_POST.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_LOW_SIDE.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_TALL_SIDE.create(wall, wallFaces, generator.modelOutput))));
        generator.registerSimpleItemModel(wall, ModelTemplates.WALL_INVENTORY.create(wall, wallFaces, generator.modelOutput));
    }

    /** Whole, then split once, then split through, each its own drawing. */
    private static void rottenTimber(BlockModelGenerators generator)
    {
        var block = SaltPitsContent.ROTTEN_TIMBER;
        var whole = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(block), generator.modelOutput);
        var models = new MultiVariant[RottenTimberBlock.SPLIT_STEPS + 1];
        models[0] = plainVariant(whole);
        for (int stage = 1; stage <= RottenTimberBlock.SPLIT_STEPS; stage++)
        {
            var suffix = "_split_" + stage;
            models[stage] = plainVariant(ModelTemplates.CUBE_ALL.createWithSuffix(block, suffix, TextureMapping.cube(TextureMapping.getBlockTexture(block, suffix)),
                    generator.modelOutput));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(RottenTimberBlock.STAGE).generate(stage -> models[stage])));
        generator.registerSimpleItemModel(block, whole);
    }

    private static JsonObject cart()
    {
        var elements = new JsonArray();
        parts(elements, TUB, "#wood");
        parts(elements, WHEELS, "#wheel");
        parts(elements, HEAP, "#ore");
        return model("ore_cart_wood", elements);
    }

    private static JsonObject wreck()
    {
        var elements = new JsonArray();
        parts(elements, WRECK_BOARDS, "#wood");
        parts(elements, WRECK_WHEEL, "#wheel");
        return model("ore_cart_wood", elements);
    }

    private static JsonObject chandelier()
    {
        var elements = new JsonArray();
        parts(elements, CHANDELIER_STEM, "#metal");
        parts(elements, CHANDELIER_RING, "#salt");
        parts(elements, CHANDELIER_DROPS, "#salt");
        parts(elements, CHANDELIER_CANDLES, "#flame");
        return model("salt_chandelier", elements);
    }

    private static JsonObject model(String particle, JsonArray elements)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/" + particle);
        textures.addProperty("wood", MODID + ":block/ore_cart_wood");
        textures.addProperty("wheel", MODID + ":block/ore_cart_wheel");
        textures.addProperty("ore", MODID + ":block/spilled_ore");
        textures.addProperty("salt", MODID + ":block/salt_chandelier");
        textures.addProperty("metal", MODID + ":block/salt_chandelier_stem");
        textures.addProperty("flame", MODID + ":block/salt_chandelier_candle");
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonArray parts(int[][] boxes, String texture)
    {
        var elements = new JsonArray();
        parts(elements, boxes, texture);
        return elements;
    }

    private static void parts(JsonArray elements, int[][] boxes, String texture)
    {
        for (int[] box : boxes)
            elements.add(box(box[0], box[1], box[2], box[3], box[4], box[5], texture));
    }

    private static void facingProp(BlockModelGenerators generator, Block block, String name, JsonObject model)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, "block/" + name);
        generator.modelOutput.accept(id, () -> model);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    private static void prop(BlockModelGenerators generator, Block block, String name, JsonObject model)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, "block/" + name);
        generator.modelOutput.accept(id, () -> model);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    /** A box whose faces take their pixels from where they lie in the block. */
    private static JsonObject box(int x0, int y0, int z0, int x1, int y1, int z1, String texture)
    {
        var faces = new JsonObject();
        faces.add("up", face(texture, x0, z0, x1, z1));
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

    /** A cube in one of its drawings at random by weight, showing the first in hand. */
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
}
