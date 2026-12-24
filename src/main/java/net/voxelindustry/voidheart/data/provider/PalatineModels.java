package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.palatine.JoiningBlock;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The palatine halls' blocks, drawn by {@code .claude/tools/palatine_textures.lua}. Ashlar, malachite and steel take, on each face, the tile of their
 * module that their place gives, so joints line up across every face. Carved stone, lit or dark, draws on each face the band its joins in that
 * face's plane make, and glyph stone one of the halls' glyphs, picked at random; lit bands and glyphs lay their grooves over again, unshaded and
 * lit in full, as the light strips are.
 */
final class PalatineModels
{
    /** How many glyphs the halls' script has, and how much likelier any one of them is than a blank between two incised lines. */
    private static final int GLYPHS = 14;
    private static final int GLYPH_WEIGHT = 6;
    private static final int BLANK_WEIGHT = 7;
    private static final int MOSAICS = 4;
    /** The fallen shard's tiles, each face of a variant taking another. */
    private static final int SHARDS = 4;

    private PalatineModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        module(generator, PalatineContent.STONE, ModuleBlock.ASHLAR, "ashlar");
        module(generator, PalatineContent.GREEN, ModuleBlock.VEINS, "malachite");
        module(generator, PalatineContent.METAL, ModuleBlock.PANELS, "metal");
        leaf(generator);
        stairs(generator);
        mosaic(generator, PalatineContent.MOSAIC, "black");
        mosaic(generator, PalatineContent.MOSAIC_SLATE, "slate");
        mosaic(generator, PalatineContent.MOSAIC_GREEN, "green");
        joined(generator, PalatineContent.CARVED, "carved_", "dressed_1");
        joined(generator, PalatineContent.CARVED_DARK, "carved_dark_", "dressed_1");
        joined(generator, PalatineContent.LIGHT, "light_", "light_3");
        glyph(generator);
        reeded(generator);
        socket(generator);
        shard(generator);
        for (var block : new Block[] { PalatineContent.GLASS, PalatineContent.CONDUIT })
            generator.createTrivialBlock(block, net.minecraft.client.data.models.model.TexturedModel.createDefault(
                    target -> TextureMapping.cube(texture(name(target))), ModelTemplates.CUBE_ALL));
    }

    private static String name(Block block)
    {
        return block.builtInRegistryHolder().key().identifier().getPath().substring("palatine_".length());
    }

    private static Material texture(String name)
    {
        return new Material(Identifier.parse(MODID + ":block/palatine/" + name));
    }

    private static String path(String name)
    {
        return MODID + ":block/palatine/" + name;
    }

    /**
     * Seen from outside, a face's texture runs left to right along the face and top to bottom down it, so the column each face takes runs with or
     * against the world's axis as the face's right hand does, and the row counts down from the top of the module. A floor of ashlar repeats its
     * courses across its depth as a wall does up its height.
     */
    private static void module(BlockModelGenerators generator, Block block, ModuleBlock.Module module, String tiles)
    {
        int sx = module.sizeX(), sy = module.sizeY(), sz = module.sizeZ();
        var dispatch = PropertyDispatch.initial(module.x(), module.y(), module.z()).generate((x, y, z) ->
        {
            int row = sy - 1 - y;
            int depth = z % sy;
            var faces = new TextureMapping()
                    .put(TextureSlot.PARTICLE, texture(tiles + "_1_1"))
                    .put(TextureSlot.NORTH, texture(tiles + "_" + (sx - 1 - x) + "_" + row))
                    .put(TextureSlot.SOUTH, texture(tiles + "_" + x + "_" + row))
                    .put(TextureSlot.EAST, texture(tiles + "_" + ((sz - 1 - z) % sx) + "_" + row))
                    .put(TextureSlot.WEST, texture(tiles + "_" + (z % sx) + "_" + row))
                    .put(TextureSlot.UP, texture(tiles + "_" + x + "_" + depth))
                    .put(TextureSlot.DOWN, texture(tiles + "_" + x + "_" + (sy - 1 - depth)));
            return BlockModelGenerators.plainVariant(ModelTemplates.CUBE.createWithSuffix(block, "_" + x + "_" + y + "_" + z, faces, generator.modelOutput));
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_1_1_1"));
    }

    /** A narrow way's leaf is the halls' steel to look at, panel for panel, whichever way it faces; open, it is not drawn. */
    private static void leaf(BlockModelGenerators generator)
    {
        var module = ModuleBlock.PANELS;
        var dispatch = PropertyDispatch.initial(module.x(), module.y(), module.z()).generate((x, y, z) ->
                BlockModelGenerators.plainVariant(ModelLocationUtils.getModelLocation(PalatineContent.METAL, "_" + x + "_" + y + "_" + z)));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(PalatineContent.LEAF).with(dispatch));
        generator.registerSimpleItemModel(PalatineContent.LEAF, ModelLocationUtils.getModelLocation(PalatineContent.METAL, "_1_1_1"));
    }

    private static void stairs(BlockModelGenerators generator)
    {
        var stairs = PalatineContent.STAIRS;
        var stone = texture("dressed_1");
        var faces = new TextureMapping().put(TextureSlot.SIDE, stone).put(TextureSlot.TOP, stone).put(TextureSlot.BOTTOM, stone);
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        var inner = ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput);
        var outer = ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs, BlockModelGenerators.plainVariant(inner),
                BlockModelGenerators.plainVariant(straight), BlockModelGenerators.plainVariant(outer)));
        generator.registerSimpleItemModel(stairs, straight);
    }

    /** Tesserae on a grid that runs on from block to block, in four variants laid at random so no floor repeats. */
    private static void mosaic(BlockModelGenerators generator, Block block, String kind)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        for (int v = 1; v <= MOSAICS; v++)
        {
            var model = ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + v, TextureMapping.cube(texture("mosaic_" + kind + "_" + v)), generator.modelOutput);
            variants.add(new Weighted<>(new Variant(model), 1));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_1"));
    }

    /** Which way along a face is its texture's right, left, top and bottom, as the band and strip tiles' ports 2, 1, 4 and 8 read them. */
    private static Direction[] frame(Direction face)
    {
        return switch (face)
        {
            case NORTH -> new Direction[] { Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN };
            case SOUTH -> new Direction[] { Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN };
            case EAST -> new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN };
            case WEST -> new Direction[] { Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN };
            case UP -> new Direction[] { Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH };
            case DOWN -> new Direction[] { Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH };
        };
    }

    /** The band tile a face shows for the joins of a state, given as a bit per direction in {@link Direction#get3DDataValue} order. */
    static int ports(Direction face, int joins)
    {
        var frame = frame(face);
        int ports = 0;
        if ((joins & (1 << frame[1].get3DDataValue())) != 0)
            ports |= 1;
        if ((joins & (1 << frame[0].get3DDataValue())) != 0)
            ports |= 2;
        if ((joins & (1 << frame[2].get3DDataValue())) != 0)
            ports |= 4;
        if ((joins & (1 << frame[3].get3DDataValue())) != 0)
            ports |= 8;
        return ports;
    }

    /** Each face is a part of its own, picked by the four joins in its plane, so six sixteens of faces draw every state. */
    private static void joined(BlockModelGenerators generator, Block block, String bands, String particle)
    {
        var parts = MultiPartGenerator.multiPart(block);
        for (var face : Direction.values())
        {
            var frame = frame(face);
            for (int ports = 0; ports < 16; ports++)
            {
                var tiles = new EnumMap<Direction, String>(Direction.class);
                tiles.put(face, bands + ports);
                var model = ModelLocationUtils.getModelLocation(block, "_" + face.getSerializedName() + "_" + ports);
                generator.modelOutput.accept(model, () -> overlaid(tiles, particle));
                parts.with(BlockModelGenerators.condition()
                        .term(JoiningBlock.JOINS.get(frame[1]), (ports & 1) != 0)
                        .term(JoiningBlock.JOINS.get(frame[0]), (ports & 2) != 0)
                        .term(JoiningBlock.JOINS.get(frame[2]), (ports & 4) != 0)
                        .term(JoiningBlock.JOINS.get(frame[3]), (ports & 8) != 0), BlockModelGenerators.plainVariant(model));
            }
        }
        generator.blockStateOutput.accept(parts);
        int across = 1 << Direction.WEST.get3DDataValue() | 1 << Direction.EAST.get3DDataValue();
        var tiles = new EnumMap<Direction, String>(Direction.class);
        for (var face : Direction.values())
            tiles.put(face, bands + ports(face, across));
        var item = ModelLocationUtils.getModelLocation(block, "_inventory");
        generator.modelOutput.accept(item, () -> overlaid(tiles, particle));
        generator.registerSimpleItemModel(block, item);
    }

    /** A frieze of glyphs picked at random, or, upright, a column of them; their tops and feet are dressed stone. */
    private static void glyph(BlockModelGenerators generator)
    {
        var block = PalatineContent.GLYPH;
        var scripts = new MultiVariant[GlyphBlock.STRIP + 1];
        for (int scroll = 1; scroll <= GlyphBlock.STRIP; scroll++)
            scripts[scroll] = script(generator, scroll);
        var dispatch = PropertyDispatch.initial(GlyphBlock.UPRIGHT, GlyphBlock.SCROLL).generate((upright, scroll) ->
        {
            if (scroll > 0)
                return scripts[scroll];
            String prefix = upright ? "glyph_col_" : "glyph_";
            var variants = new ArrayList<Weighted<Variant>>();
            for (int k = 0; k <= GLYPHS; k++)
            {
                String tile = prefix + (k == 0 ? "blank" : k);
                var faces = new EnumMap<Direction, String>(Direction.class);
                for (var face : Direction.values())
                    faces.put(face, face.getAxis().isHorizontal() ? tile : "dressed_" + (1 + k % 4));
                var model = ModelLocationUtils.getModelLocation(block, (upright ? "_col_" : "_") + (k == 0 ? "blank" : k));
                generator.modelOutput.accept(model, () -> overlaid(faces, "dressed_1"));
                variants.add(new Weighted<>(new Variant(model), k == 0 ? BLANK_WEIGHT : GLYPH_WEIGHT));
            }
            return new MultiVariant(WeightedList.of(variants));
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_1"));
    }

    /** A stretch of a stele's script: dressed stone between two incised lines, still, and over it the glyphs climbing, an animated sprite of its own. */
    private static MultiVariant script(BlockModelGenerators generator, int scroll)
    {
        var model = ModelLocationUtils.getModelLocation(PalatineContent.GLYPH, "_script_" + scroll);
        generator.modelOutput.accept(model, () ->
        {
            var base = new EnumMap<Direction, String>(Direction.class);
            for (var face : Direction.values())
                base.put(face, face.getAxis().isHorizontal() ? "glyph_col_blank" : "dressed_" + (1 + scroll % 4));
            var json = overlaid(base, "dressed_1");
            var climbing = new JsonObject();
            for (var face : Direction.Plane.HORIZONTAL)
                climbing.add(face.getSerializedName(), face(face.getSerializedName(), "#script"));
            json.getAsJsonObject("textures").add("script", translucent(path("script_" + scroll)));
            json.getAsJsonArray("elements").add(cube(climbing, true));
            return json;
        });
        return BlockModelGenerators.plainVariant(model);
    }

    private static void reeded(BlockModelGenerators generator)
    {
        var block = PalatineContent.REEDED;
        var model = ModelTemplates.CUBE_COLUMN.create(block, TextureMapping.column(texture("reeded"), texture("dressed_2")), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(block, BlockModelGenerators.plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    private static void socket(BlockModelGenerators generator)
    {
        var block = PalatineContent.SOCKET;
        var faces = new EnumMap<Direction, String>(Direction.class);
        for (var face : Direction.values())
            faces.put(face, "socket");
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, () -> overlaid(faces, "socket"));
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    /** A fallen shard's crystal in its variants, laid at random, each starred by a lit overlay. */
    private static void shard(BlockModelGenerators generator)
    {
        var block = PalatineContent.SHARD;
        var variants = new ArrayList<Weighted<Variant>>();
        for (int v = 0; v < SHARDS; v++)
        {
            var faces = new EnumMap<Direction, String>(Direction.class);
            for (var face : Direction.values())
                faces.put(face, "shard_" + ((v + face.ordinal()) % SHARDS));
            var model = ModelLocationUtils.getModelLocation(block, "_" + v);
            generator.modelOutput.accept(model, () -> overlaid(faces, "shard_0"));
            variants.add(new Weighted<>(new Variant(model), 1));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_0"));
    }

    /**
     * Which tiles have lit grooves to lay over again: the glyphs, the lit bands, the strips' filaments and the socket, never a blank, a dark band, a face
     * with no band or a strip's face inside a field of strips.
     */
    private static boolean glows(String tile)
    {
        if (tile.startsWith("carved_dark_") || tile.equals("carved_0") || tile.equals("light_15"))
            return false;
        return tile.equals("socket") || tile.startsWith("shard_") || tile.startsWith("glyph_") && !tile.endsWith("blank") || tile.startsWith("carved_") || tile.startsWith("light_");
    }

    /**
     * A cube drawing each face given its tile, then, over the faces whose tile has lit grooves, those grooves unshaded and lit in full. The grooves are
     * forced translucent, so their mean mipmaps fade a far line by the share of the pixel it covers rather than cutting it into texels that flicker
     * as the camera moves. A face given no tile is left out.
     */
    private static JsonObject overlaid(Map<Direction, String> tiles, String particle)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", path(particle));
        var base = new JsonObject();
        var glow = new JsonObject();
        for (var face : tiles.keySet())
        {
            String name = face.getSerializedName();
            String tile = tiles.get(face);
            textures.addProperty(name, path(tile));
            base.add(name, face(name, "#" + name));
            if (glows(tile))
            {
                textures.add(name + "_glow", translucent(path(tile + "_glow")));
                glow.add(name, face(name, "#" + name + "_glow"));
            }
        }
        var elements = new JsonArray();
        elements.add(cube(base, false));
        if (!glow.isEmpty())
            elements.add(cube(glow, true));
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
    }

    private static JsonObject translucent(String sprite)
    {
        var json = new JsonObject();
        json.addProperty("sprite", sprite);
        json.addProperty("force_translucent", true);
        return json;
    }

    private static JsonObject face(String cull, String texture)
    {
        var json = new JsonObject();
        json.addProperty("texture", texture);
        json.addProperty("cullface", cull);
        return json;
    }

    private static JsonObject cube(JsonObject faces, boolean lit)
    {
        var element = new JsonObject();
        element.add("from", vector(0, 0, 0));
        element.add("to", vector(16, 16, 16));
        if (lit)
        {
            element.addProperty("shade", false);
            element.addProperty("light_emission", 15);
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
}
