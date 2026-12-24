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
import net.voxelindustry.voidheart.common.content.palatine.forge.CoalsBlock;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeFireBlock;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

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
    private static final int FLAMES = 2;

    private PalatineModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        module(generator, PalatineContent.STONE, ModuleBlock.ASHLAR, PalatineModels::texture, "ashlar");
        module(generator, PalatineContent.GREEN, ModuleBlock.VEINS, PalatineModels::texture, "malachite");
        module(generator, PalatineContent.METAL, ModuleBlock.PANELS, PalatineModels::texture, "metal");
        leaf(generator);
        stairs(generator, PalatineContent.STAIRS, texture("dressed_1"));
        module(generator, SeneschalContent.ARM, ModuleBlock.ASHLAR, PalatineModels::texture, "ashlar");
        stairs(generator, SeneschalContent.ARM_STAIRS, texture("dressed_1"));
        mosaic(generator, PalatineContent.MOSAIC, "black");
        mosaic(generator, PalatineContent.MOSAIC_SLATE, "slate");
        mosaic(generator, PalatineContent.MOSAIC_GREEN, "green");
        joined(generator, PalatineContent.CARVED, "carved_", "dressed_1");
        joined(generator, PalatineContent.CARVED_DARK, "carved_dark_", "dressed_1");
        joined(generator, PalatineContent.LIGHT, "light_", "light_3");
        joined(generator, PalatineContent.LIGHT_DARK, "light_dark_", "light_dark_3");
        glyph(generator, PalatineContent.GLYPH, "glyph_");
        glyph(generator, PalatineContent.GLYPH_DARK, "glyph_dark_");
        weighted(generator, PalatineContent.CRACKED, "palatine/cracked_", 3, 2, 1, 1);
        weighted(generator, PalatineContent.SCORCHED, "palatine/scorched_", 1, 1, 1, 1);
        hull(generator);
        reeded(generator);
        socket(generator);
        shard(generator);
        forge(generator);
        for (var block : new Block[] { PalatineContent.GLASS, PalatineContent.CONDUIT })
            generator.createTrivialBlock(block, net.minecraft.client.data.models.model.TexturedModel.createDefault(
                    target -> TextureMapping.cube(texture(name(target))), ModelTemplates.CUBE_ALL));
    }

    private static String name(Block block)
    {
        return block.builtInRegistryHolder().key().identifier().getPath().substring("palatine_".length());
    }

    private static Material kernacian(String name)
    {
        return new Material(Identifier.parse(MODID + ":block/kernacian/" + name));
    }

    /** What the Kernacian machines are plated and framed with: hull plate in its module, its stairs, torn plate, girders, grilles and dead lenses. */
    private static void hull(BlockModelGenerators generator)
    {
        module(generator, WreckContent.PLATE, ModuleBlock.HULL, PalatineModels::kernacian, "plate");
        stairs(generator, WreckContent.PLATE_STAIRS, kernacian("plate_2_1"));
        weighted(generator, WreckContent.PLATE_TORN, "kernacian/torn_", 4, 2, 0, 1);
        var girder = ModelTemplates.CUBE_COLUMN.create(WreckContent.GIRDER, TextureMapping.column(kernacian("girder"), kernacian("girder_end")), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createAxisAlignedPillarBlock(WreckContent.GIRDER, BlockModelGenerators.plainVariant(girder)));
        generator.registerSimpleItemModel(WreckContent.GIRDER, girder);
        weighted(generator, WreckContent.GRILLE, "kernacian/grille", 1);
        weighted(generator, WreckContent.LENS, "kernacian/lens", 1);

        // The machines and the pylons draw themselves from one block entity each, so their blocks only need dust and an icon
        for (var block : java.util.List.of(WreckContent.WRECK, WreckContent.WRECK_BODY, WreckContent.PYLON))
        {
            var dust = kernacian(block == WreckContent.PYLON ? "girder" : "plate_2_1");
            var particles = ModelTemplates.PARTICLE_ONLY.create(block, TextureMapping.particle(dust), generator.modelOutput);
            generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(particles)));
            generator.registerSimpleItemModel(block, generator.createFlatItemModel(block.asItem(), dust));
        }
        var casket = net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(WreckContent.CASKET);
        generator.modelOutput.accept(casket, PalatineModels::casket);
        generator.blockStateOutput.accept(net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(WreckContent.CASKET, BlockModelGenerators.plainVariant(casket))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(WreckContent.CASKET, casket);
    }

    /** The strongbox: its body, its lid a pixel wider all round, and a lock standing off its front. */
    private static JsonObject casket()
    {
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/kernacian/casket");
        for (var name : new String[] { "side", "front", "top" })
            textures.addProperty(name, MODID + ":block/kernacian/casket" + (name.equals("side") ? "" : "_" + name));
        model.add("textures", textures);
        var elements = new JsonArray();
        elements.add(casketPart(2, 0, 4, 14, 7, 12));
        elements.add(casketPart(1, 7, 3, 15, 11, 13));
        elements.add(casketPart(6, 5, 2, 10, 9, 4));
        model.add("elements", elements);
        return model;
    }

    private static JsonObject casketPart(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        var part = new JsonObject();
        part.add("from", vector(x0, y0, z0));
        part.add("to", vector(x1, y1, z1));
        var faces = new JsonObject();
        for (var side : Direction.values())
        {
            var face = new JsonObject();
            boolean flat = side.getAxis() == Direction.Axis.Y;
            face.addProperty("texture", flat ? "#top" : side == Direction.NORTH ? "#front" : "#side");
            face.add("uv", flat ? vector(x0, z0, x1, z1) : side.getAxis() == Direction.Axis.Z ? vector(x0, 16 - y1, x1, 16 - y0) : vector(z0, 16 - y1, z1, 16 - y0));
            faces.add(side.getSerializedName(), face);
        }
        part.add("faces", faces);
        return part;
    }

    /** A cube of one tile a side, drawn at random from as many as it is given weights for, or from the one; a tile weighing nothing is left out. */
    private static void weighted(BlockModelGenerators generator, Block block, String tiles, int... weights)
    {
        var variants = new ArrayList<Weighted<Variant>>();
        for (int v = 1; v <= weights.length; v++)
        {
            if (weights[v - 1] == 0)
                continue;
            var tile = new Material(Identifier.parse(MODID + ":block/" + tiles + (weights.length == 1 ? "" : v)));
            variants.add(new Weighted<>(new Variant(ModelTemplates.CUBE_ALL.createWithSuffix(block, "_" + v, TextureMapping.cube(tile), generator.modelOutput)), weights[v - 1]));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, new MultiVariant(WeightedList.of(variants))));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_1"));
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
    private static void module(BlockModelGenerators generator, Block block, ModuleBlock.Module module, Function<String, Material> texture, String tiles)
    {
        int sx = module.sizeX(), sy = module.sizeY(), sz = module.sizeZ();
        var dispatch = PropertyDispatch.initial(module.x(), module.y(), module.z()).generate((x, y, z) ->
        {
            int row = sy - 1 - y;
            int depth = z % sy;
            var faces = new TextureMapping()
                    .put(TextureSlot.PARTICLE, texture.apply(tiles + "_1_1"))
                    .put(TextureSlot.NORTH, texture.apply(tiles + "_" + (sx - 1 - x) + "_" + row))
                    .put(TextureSlot.SOUTH, texture.apply(tiles + "_" + x + "_" + row))
                    .put(TextureSlot.EAST, texture.apply(tiles + "_" + ((sz - 1 - z) % sx) + "_" + row))
                    .put(TextureSlot.WEST, texture.apply(tiles + "_" + (z % sx) + "_" + row))
                    .put(TextureSlot.UP, texture.apply(tiles + "_" + x + "_" + depth))
                    .put(TextureSlot.DOWN, texture.apply(tiles + "_" + x + "_" + (sy - 1 - depth)));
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

    private static void stairs(BlockModelGenerators generator, Block stairs, Material stone)
    {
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
    private static void glyph(BlockModelGenerators generator, Block block, String glyphs)
    {
        // Only the lit stone's script climbs: gone out, it stands still
        var scripts = new MultiVariant[GlyphBlock.STRIP + 1];
        for (int scroll = 1; scroll <= GlyphBlock.STRIP; scroll++)
            scripts[scroll] = block == PalatineContent.GLYPH ? script(generator, scroll) : null;
        var still = Map.of(false, still(generator, block, glyphs, false), true, still(generator, block, glyphs, true));
        var dispatch = PropertyDispatch.initial(GlyphBlock.UPRIGHT, GlyphBlock.SCROLL).generate((upright, scroll) -> scripts[scroll] != null ? scripts[scroll] : still.get(upright));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_1"));
    }

    private static MultiVariant still(BlockModelGenerators generator, Block block, String glyphs, boolean upright)
    {
        String prefix = upright ? glyphs + "col_" : glyphs;
        var variants = new ArrayList<Weighted<Variant>>();
        for (int k = 0; k <= GLYPHS; k++)
        {
            String tile = k == 0 ? (upright ? "glyph_col_blank" : "glyph_blank") : prefix + k;
            var faces = new EnumMap<Direction, String>(Direction.class);
            for (var face : Direction.values())
                faces.put(face, face.getAxis().isHorizontal() ? tile : "dressed_" + (1 + k % 4));
            var model = ModelLocationUtils.getModelLocation(block, (upright ? "_col_" : "_") + (k == 0 ? "blank" : k));
            generator.modelOutput.accept(model, () -> overlaid(faces, "dressed_1"));
            variants.add(new Weighted<>(new Variant(model), k == 0 ? BLANK_WEIGHT : GLYPH_WEIGHT));
        }
        return new MultiVariant(WeightedList.of(variants));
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

    /** The forge's doors, its coals, alight or cold, and its fire, two crossed sheets twice a block's size that aren't there while it is out. */
    private static void forge(BlockModelGenerators generator)
    {
        generator.createTrivialBlock(ForgeContent.PASSAGE, net.minecraft.client.data.models.model.TexturedModel.createDefault(
                target -> TextureMapping.cube(texture(name(target))), ModelTemplates.CUBE_ALL));

        var coals = new String[] { "coals", "coals_cold" };
        for (var tile : coals)
        {
            var faces = new EnumMap<Direction, String>(Direction.class);
            for (var face : Direction.values())
                faces.put(face, tile);
            generator.modelOutput.accept(Identifier.parse(path(tile)), () -> overlaid(faces, tile));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(ForgeContent.COALS).with(PropertyDispatch.initial(CoalsBlock.LIT)
                .select(true, BlockModelGenerators.plainVariant(Identifier.parse(path(coals[0]))))
                .select(false, BlockModelGenerators.plainVariant(Identifier.parse(path(coals[1]))))));
        generator.registerSimpleItemModel(ForgeContent.COALS, Identifier.parse(path(coals[0])));

        var burning = new ArrayList<Weighted<Variant>>();
        for (int v = 0; v < FLAMES; v++)
        {
            var model = Identifier.parse(path("fire_" + v));
            String sprite = path("fire_" + v);
            generator.modelOutput.accept(model, () -> fire(sprite));
            burning.add(new Weighted<>(new Variant(model), 1));
        }
        var out = ModelTemplates.PARTICLE_ONLY.create(ForgeContent.FIRE, TextureMapping.particle(texture("coals_cold")), generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(ForgeContent.FIRE).with(PropertyDispatch.initial(ForgeFireBlock.LIT)
                .select(true, new MultiVariant(WeightedList.of(burning)))
                .select(false, BlockModelGenerators.plainVariant(out))));
        generator.registerSimpleItemModel(ForgeContent.FIRE, generator.createFlatItemModel(ForgeContent.FIRE.asItem(), texture("fire_1")));
    }

    private static JsonObject fire(String sprite)
    {
        var model = new JsonObject();
        model.addProperty("ambientocclusion", false);
        var textures = new JsonObject();
        textures.addProperty("particle", sprite);
        textures.addProperty("fire", sprite);
        model.add("textures", textures);
        var elements = new JsonArray();
        for (int turn : new int[] { 45, -45 })
        {
            var element = new JsonObject();
            element.add("from", vector(-8, 0, 8));
            element.add("to", vector(24, 32, 8));
            element.addProperty("shade", false);
            element.addProperty("light_emission", 15);
            var rotation = new JsonObject();
            rotation.add("origin", vector(8, 0, 8));
            rotation.addProperty("axis", "y");
            rotation.addProperty("angle", turn);
            element.add("rotation", rotation);
            var faces = new JsonObject();
            for (var side : new String[] { "north", "south" })
            {
                var face = new JsonObject();
                face.addProperty("texture", "#fire");
                face.add("uv", vector(0, 0, 16, 16));
                faces.add(side, face);
            }
            element.add("faces", faces);
            elements.add(element);
        }
        model.add("elements", elements);
        return model;
    }

    /**
     * Which tiles have lit grooves to lay over again: the glyphs, the lit bands, the strips' filaments and the socket, never a blank, a dark band, a face
     * with no band, a strip's face inside a field of strips, or a strip or a glyph gone out.
     */
    private static boolean glows(String tile)
    {
        if (tile.startsWith("carved_dark_") || tile.startsWith("light_dark_") || tile.startsWith("glyph_dark_") || tile.equals("carved_0") || tile.equals("light_15"))
            return false;
        return tile.equals("socket") || tile.equals("coals") || tile.startsWith("shard_") || tile.startsWith("glyph_") && !tile.endsWith("blank") || tile.startsWith("carved_") || tile.startsWith("light_");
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
