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
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.theatre.LimelightBlock;
import net.voxelindustry.voidheart.common.content.theatre.PaintedCeilingBlock;
import net.voxelindustry.voidheart.common.content.theatre.StageTrapBlock;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Grand Theatre's blocks, drawn by {@code .claude/tools/theatre_textures.lua}: its plaster, velvet, boards and marble in random drawings, the painted
 * ceiling cut into tiles, the stage trap shut and hanging open, the chandelier and the limelight, and the props written from their boxes.
 */
final class TheatreModels
{
    private static final Map<Character, String> SIDES = Map.of('n', "north", 's', "south", 'e', "east", 'w', "west", 'u', "up", 'd', "down");
    private static final String PROPS = MODID + ":block/theatre/";
    private static final String BLOCKS = MODID + ":block/";

    /** How thick the trap's board is as it hangs from its hinge. */
    private static final int FLAP_THICKNESS = 2;

    /** The chandelier, in pixels from the hub block's corner: its candles stand on a ring one block out, matching ChandelierBlock's flames. */
    private static final int RING_Y = -6;
    private static final int CANDLE_TOP = -2;
    private static final double CANDLE_RADIUS = 16.8;
    private static final int CANDLES = 8;

    private TheatreModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        var plaster = varied(generator, TheatreContent.THEATRE_PLASTER, new String[] { "", "_1", "_2" }, 8, 1, 1);
        family(generator, plaster, TheatreContent.THEATRE_PLASTER, TheatreContent.THEATRE_PLASTER_STAIRS, TheatreContent.THEATRE_PLASTER_SLAB,
                TheatreContent.THEATRE_PLASTER_WALL);
        generator.createTrivialCube(TheatreContent.PLASTER_PANEL);
        column(generator, TheatreContent.GILT_CORNICE, TextureMapping.getBlockTexture(TheatreContent.GILT_CORNICE),
                TextureMapping.getBlockTexture(TheatreContent.THEATRE_PLASTER));
        pillar(generator, TheatreContent.PLASTER_PILASTER);
        paintedCeiling(generator);

        varied(generator, TheatreContent.CRIMSON_VELVET, new String[] { "", "_1" }, 5, 1);

        var boards = varied(generator, TheatreContent.STAGE_BOARDS, new String[] { "", "_1", "_2" }, 5, 4, 1);
        family(generator, boards, TheatreContent.STAGE_BOARDS, TheatreContent.STAGE_BOARD_STAIRS, TheatreContent.STAGE_BOARD_SLAB, null);
        stageTrap(generator);
        generator.createTrivialCube(TheatreContent.STAGE_LIFT);
        generator.createTrivialCube(TheatreContent.FLY_TIMBER);
        pillar(generator, TheatreContent.FLY_TIMBER_BEAM);

        var marble = varied(generator, TheatreContent.THEATRE_MARBLE, new String[] { "", "_1", "_2" }, 6, 3, 1);
        family(generator, marble, TheatreContent.THEATRE_MARBLE, TheatreContent.THEATRE_MARBLE_STAIRS, TheatreContent.THEATRE_MARBLE_SLAB, null);
        generator.createTrivialCube(TheatreContent.MARBLE_INLAY);

        chandelier(generator);
        limelight(generator);

        for (var prop : TheatreProp.values())
            prop(generator, TheatreContent.prop(prop), prop.boxes());
        prop(generator, TheatreContent.LIFT_WINCH, TheatreProp.WINCH.boxes());
    }

    /** Stairs, slab and wall cut from the first drawing, since a cut face can't show which drawing it came from. */
    private static void family(BlockModelGenerators generator, MultiVariant full, Block base, Block stairs, Block slab, Block wall)
    {
        var texture = TextureMapping.getBlockTexture(base);
        var faces = new TextureMapping().put(TextureSlot.SIDE, texture).put(TextureSlot.TOP, texture).put(TextureSlot.BOTTOM, texture);

        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), plainVariant(straight),
                plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, plainVariant(bottom),
                plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);

        if (wall == null)
            return;
        var wallFaces = new TextureMapping().put(TextureSlot.WALL, texture);
        generator.blockStateOutput.accept(BlockModelGenerators.createWall(wall,
                plainVariant(ModelTemplates.WALL_POST.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_LOW_SIDE.create(wall, wallFaces, generator.modelOutput)),
                plainVariant(ModelTemplates.WALL_TALL_SIDE.create(wall, wallFaces, generator.modelOutput))));
        generator.registerSimpleItemModel(wall, ModelTemplates.WALL_INVENTORY.create(wall, wallFaces, generator.modelOutput));
    }

    /** A band running round the block's sides with plain ends, upright only: a cornice always lies level. */
    private static void column(BlockModelGenerators generator, Block block, Material side, Material end)
    {
        var model = ModelTemplates.CUBE_COLUMN.create(block, TextureMapping.column(side, end), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    private static void pillar(BlockModelGenerators generator, Block block)
    {
        var textures = TextureMapping.column(TextureMapping.getBlockTexture(block), TextureMapping.getBlockTexture(block, "_top"));
        var upright = ModelTemplates.CUBE_COLUMN.create(block, textures, generator.modelOutput);
        var lying = ModelTemplates.CUBE_COLUMN_HORIZONTAL.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createRotatedPillarWithHorizontalVariant(block, plainVariant(upright), plainVariant(lying)));
        generator.registerSimpleItemModel(block, upright);
    }

    /**
     * Each tile shows its piece of the fresco on its underside and plain plaster elsewhere. A piece further south takes the strip above in the picture, as a
     * down face runs its texture from south to north, so the picture runs on unbroken from tile to tile.
     */
    private static void paintedCeiling(BlockModelGenerators generator)
    {
        var block = TheatreContent.PAINTED_CEILING;
        int span = PaintedCeilingBlock.SPAN;
        int step = 16 / span;
        var models = new Identifier[span * span];
        for (int part = 0; part < span * span; part++)
        {
            int u = part % span * step;
            int v = (span - 1 - part / span) * step;
            var id = Identifier.fromNamespaceAndPath(MODID, "block/painted_ceiling_" + part);
            models[part] = id;
            generator.modelOutput.accept(id, () -> ceilingTile(u, v, step));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(PaintedCeilingBlock.PART).generate(part -> plainVariant(models[part]))));
        generator.registerSimpleItemModel(block, models[span * span / 2 + span / 2]);
    }

    private static JsonObject ceilingTile(int u, int v, int step)
    {
        var faces = new JsonObject();
        for (var side : SIDES.values())
        {
            var face = new JsonObject();
            face.addProperty("texture", side.equals("down") ? "#fresco" : "#plaster");
            face.addProperty("cullface", side);
            if (side.equals("down"))
                face.add("uv", array(u, v, u + step, v + step));
            faces.add(side, face);
        }
        var element = new JsonObject();
        element.add("from", array(0, 0, 0));
        element.add("to", array(16, 16, 16));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);

        var textures = new JsonObject();
        textures.addProperty("particle", BLOCKS + "theatre_plaster");
        textures.addProperty("plaster", BLOCKS + "theatre_plaster");
        textures.addProperty("fresco", BLOCKS + "painted_ceiling");
        return model(textures, elements);
    }

    /** Shut or creaking it is a board like the stage around it; open, its board hangs from the hinge side of the cell. */
    private static void stageTrap(BlockModelGenerators generator)
    {
        var block = TheatreContent.STAGE_TRAP;
        var shut = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(block), generator.modelOutput);
        var open = ModelLocationUtils.getModelLocation(block, "_open");
        generator.modelOutput.accept(open, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "stage_trap");
            textures.addProperty("board", BLOCKS + "stage_trap");
            var elements = new JsonArray();
            elements.add(box(0, 0, 0, 16, 16, FLAP_THICKNESS, "#board"));
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(StageTrapBlock.PHASE).generate(phase ->
                        plainVariant(phase == StageTrapBlock.Phase.OPEN ? open : shut)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, shut);
    }

    /** Gilt arms crossing under the hub, a ring of candles one block out and crystal drops hanging between them. */
    private static void chandelier(BlockModelGenerators generator)
    {
        var block = TheatreContent.CHANDELIER;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var elements = new JsonArray();
            elements.add(box(7, 6, 7, 9, 16, 9, "#gilt"));
            elements.add(box(5, -2, 5, 11, 6, 11, "#gilt"));
            elements.add(box(6, -6, 6, 10, -2, 10, "#crystal"));
            elements.add(box(7, -12, 7, 9, -6, 9, "#gilt"));
            elements.add(box(-9, RING_Y, 7, 25, RING_Y + 1, 9, "#gilt"));
            elements.add(box(7, RING_Y, -9, 9, RING_Y + 1, 25, "#gilt"));
            // A square ring through the diagonal candles
            elements.add(box(-4, RING_Y, -4, 20, RING_Y + 1, -3, "#gilt"));
            elements.add(box(-4, RING_Y, 19, 20, RING_Y + 1, 20, "#gilt"));
            elements.add(box(-4, RING_Y, -3, -3, RING_Y + 1, 19, "#gilt"));
            elements.add(box(19, RING_Y, -3, 20, RING_Y + 1, 19, "#gilt"));
            for (int candle = 0; candle < CANDLES; candle++)
            {
                double angle = candle * Math.PI * 2 / CANDLES;
                int x = (int) Math.round(8 + Math.cos(angle) * CANDLE_RADIUS);
                int z = (int) Math.round(8 + Math.sin(angle) * CANDLE_RADIUS);
                elements.add(box(x - 2, RING_Y + 1, z - 2, x + 2, RING_Y + 2, z + 2, "#gilt"));
                elements.add(box(x - 1, RING_Y + 2, z - 1, x + 1, CANDLE_TOP, z + 1, "#wax"));
                // A drop under every candle, longer under those on the arms
                int drop = candle % 2 == 0 ? 6 : 4;
                elements.add(box(x - 1, RING_Y - drop, z - 1, x, RING_Y, z, "#crystal"));
            }
            // Drops along the ring's sides, between the candles
            for (int[] at : new int[][] { { 2, -4 }, { 14, -4 }, { 2, 19 }, { 14, 19 }, { -4, 2 }, { -4, 14 }, { 19, 2 }, { 19, 14 } })
                elements.add(box(at[0], RING_Y - 3, at[1], at[0] + 1, RING_Y, at[1] + 1, "#crystal"));

            var textures = new JsonObject();
            textures.addProperty("particle", PROPS + "gilt");
            textures.addProperty("gilt", PROPS + "gilt");
            textures.addProperty("wax", PROPS + "wax");
            textures.addProperty("crystal", PROPS + "crystal");
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(id)));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * The stand is the block's model, turned to its facing. The lamp is a model of its own, drawn turned by the limelight's renderer as it sweeps, and only
     * the item shows both.
     */
    private static void limelight(BlockModelGenerators generator)
    {
        var block = TheatreContent.LIMELIGHT;
        var stand = ModelLocationUtils.getModelLocation(block);
        var head = ModelLocationUtils.getModelLocation(block, "_head");
        var whole = ModelLocationUtils.getModelLocation(block, "_whole");
        generator.modelOutput.accept(stand, () -> limelightModel(standBoxes()));
        generator.modelOutput.accept(head, () -> limelightModel(headBoxes()));
        generator.modelOutput.accept(whole, () ->
        {
            var boxes = new ArrayList<>(standBoxes());
            boxes.addAll(headBoxes());
            return limelightModel(boxes);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(LimelightBlock.HEAD).generate(isHead -> plainVariant(isHead ? head : stand)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, whole);
    }

    private static List<JsonObject> standBoxes()
    {
        return List.of(
                box(4, 0, 4, 12, 1, 12, "#iron"),
                box(7, 1, 7, 9, 7, 9, "#iron"),
                box(3, 7, 7, 13, 8, 9, "#iron"),
                box(3, 8, 7, 4, 11, 9, "#iron"),
                box(12, 8, 7, 13, 11, 9, "#iron"));
    }

    /** Facing north with its pivot on the yoke, ten pixels up: the drum, its lens, the hood over the lens and the chimney. */
    private static List<JsonObject> headBoxes()
    {
        return List.of(
                box(5, 7, 2, 11, 13, 13, "#brass"),
                box(6, 8, 1, 10, 12, 2, "#lens"),
                box(5, 13, 1, 11, 14, 5, "#iron"),
                box(7, 13, 9, 9, 16, 11, "#iron"),
                box(4, 9, 7, 5, 11, 9, "#iron"),
                box(11, 9, 7, 12, 11, 9, "#iron"));
    }

    private static JsonObject limelightModel(List<JsonObject> boxes)
    {
        var elements = new JsonArray();
        boxes.forEach(elements::add);
        var textures = new JsonObject();
        textures.addProperty("particle", PROPS + "brass");
        textures.addProperty("iron", PROPS + "iron_dark");
        textures.addProperty("brass", PROPS + "brass");
        textures.addProperty("lens", PROPS + "lens");
        return model(textures, elements);
    }

    /** A prop written from its boxes and turned to its four facings; faces without corners of their own show the texture where the box stands. */
    private static void prop(BlockModelGenerators generator, Block block, List<UnderwayPropBox> boxes)
    {
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () -> propModel(boxes));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    private static JsonObject propModel(List<UnderwayPropBox> boxes)
    {
        var used = new TreeSet<String>();
        var elements = new JsonArray();
        for (var box : boxes)
        {
            used.add(box.texture());
            var faces = new JsonObject();
            for (var side : SIDES.values())
                faces.add(side, face("#" + box.texture()));
            for (var face : box.faces())
            {
                used.add(face.texture());
                var json = face("#" + face.texture());
                json.add("uv", array(face.u(), face.v(), face.u() + box.faceWidth(face.side()), face.v() + box.faceHeight(face.side())));
                faces.add(SIDES.get(face.side()), json);
            }
            var element = new JsonObject();
            element.add("from", array(box.x0(), box.y0(), box.z0()));
            element.add("to", array(box.x1(), box.y1(), box.z1()));
            element.add("faces", faces);
            elements.add(element);
        }
        var textures = new JsonObject();
        textures.addProperty("particle", PROPS + boxes.getFirst().texture());
        for (var name : used)
            textures.addProperty(name, PROPS + name);
        return model(textures, elements);
    }

    /**
     * A box with every face showing the texture where it stands in the block. A box reaching past the block, as the chandelier's ring does, gets its
     * corners wrapped back onto the texture, since a face left to work them out would read past its sprite into its neighbours on the atlas.
     */
    private static JsonObject box(int x0, int y0, int z0, int x1, int y1, int z1, String texture)
    {
        var faces = new JsonObject();
        for (var side : SIDES.values())
        {
            var face = face(texture);
            if (Math.min(Math.min(x0, y0), z0) < 0 || Math.max(Math.max(x1, y1), z1) > 16)
            {
                int[] u = switch (side)
                {
                    case "east", "west" -> wrapped(z0, z1);
                    default -> wrapped(x0, x1);
                };
                int[] v = side.equals("up") || side.equals("down") ? wrapped(z0, z1) : wrapped(16 - y1, 16 - y0);
                face.add("uv", array(u[0], v[0], u[1], v[1]));
            }
            faces.add(side, face);
        }
        var element = new JsonObject();
        element.add("from", array(x0, y0, z0));
        element.add("to", array(x1, y1, z1));
        element.add("faces", faces);
        return element;
    }

    /** A span of pixels moved onto the texture, and squeezed onto it if it is longer. */
    private static int[] wrapped(int from, int to)
    {
        int length = Math.min(to - from, 16);
        int start = Math.floorMod(from, 16);
        if (start + length > 16)
            start = 16 - length;
        return new int[] { start, start + length };
    }

    private static JsonObject face(String texture)
    {
        var face = new JsonObject();
        face.addProperty("texture", texture);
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
}
