package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Direction;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.underway.UnderwayArrowSignBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayEmbrasureBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayHatchBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMosaicBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySurgeDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayTrackBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.underway.MosaicDoor;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Writes each Underway prop's model from its boxes, with its four facings and an item that shows the same model, and the blocks the Underway is built of. */
final class UnderwayPropModels
{
    /** A texture drawn in place of another, glowing at a light from 0 to 15. */
    private record Glow(String texture, int light)
    {
    }

    /** A cooking cell case: its metal red-hot and its cells brighter still, the iron of its rack left as it was. */
    private static final Map<String, Glow> HOT = Map.of("lead", new Glow("cell_hot", 11), "copper", new Glow("cell_hot", 11), "brass", new Glow("cell_hot", 11),
            "rubrum", new Glow("rubrum_hot", 15));
    private static final Map<Character, String> SIDES = Map.of('n', "north", 's', "south", 'e', "east", 'w', "west", 'u', "up", 'd', "down");
    private static final String TEXTURES = MODID + ":block/underway/";
    private static final TextureSlot MOSAIC_INK = TextureSlot.create("ink");
    /** A tile of the mosaic with ink laid over it, hand-written in assets/voidheart/models/block. */
    private static final ModelTemplate MOSAIC_INKED = new ModelTemplate(Optional.of(Identifier.fromNamespaceAndPath(MODID, "block/template_mosaic_inked")), Optional.empty(),
            TextureSlot.ALL, MOSAIC_INK);
    /** The tile of the mosaic its item shows: the eye down the gullet. */
    private static final int MOSAIC_ICON = 15 + 7;

    private UnderwayPropModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        cube(generator, VoidHeartBlocks.UNDERWAY_CONCRETE, "concrete");
        cube(generator, VoidHeartBlocks.UNDERWAY_STAINED_CONCRETE, "concrete_stained");
        cube(generator, VoidHeartBlocks.UNDERWAY_ARMOUR, "steel_plate");
        cube(generator, VoidHeartBlocks.UNDERWAY_FORMED_CONCRETE, "concrete_formed");
        cube(generator, VoidHeartBlocks.UNDERWAY_CRACKED_CONCRETE, "concrete_cracked");
        banded(generator, VoidHeartBlocks.UNDERWAY_HAZARD_ARMOUR, "armour_hazard_upright", "steel_plate");
        cube(generator, VoidHeartBlocks.UNDERWAY_BLAST_GATE, "blast_gate");
        cube(generator, VoidHeartBlocks.UNDERWAY_SHUTTER, "shutter");
        surgeDoor(generator);
        cube(generator, VoidHeartBlocks.UNDERWAY_GRATING, "grating");
        cube(generator, VoidHeartBlocks.UNDERWAY_BALLAST, "ballast");
        cube(generator, VoidHeartBlocks.UNDERWAY_RUBBLE, "rubble");
        track(generator, VoidHeartBlocks.UNDERWAY_TRUNK_RAIL, "trunk_rail");
        track(generator, VoidHeartBlocks.UNDERWAY_TRACK_TIE, "track_tie");
        track(generator, VoidHeartBlocks.UNDERWAY_FEEDER_RAIL, "feeder_rail");
        generator.createDoor(VoidHeartBlocks.UNDERWAY_DOOR);
        mosaic(generator);

        var stairs = VoidHeartBlocks.UNDERWAY_STEEL_STAIRS;
        var tread = new Material(Identifier.parse(TEXTURES + "tread"));
        var treads = new TextureMapping().put(TextureSlot.BOTTOM, tread).put(TextureSlot.TOP, tread).put(TextureSlot.SIDE, tread);
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, treads, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs, plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, treads, generator.modelOutput)),
                plainVariant(straight), plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, treads, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var hatch = VoidHeartBlocks.UNDERWAY_HATCH;
        var plating = new Material(Identifier.parse(TEXTURES + "hatch_plate"));
        var edging = new Material(Identifier.parse(TEXTURES + "hatch_edge"));
        var plate = plainVariant(ModelTemplates.CUBE_ALL.create(hatch, TextureMapping.cube(plating), generator.modelOutput));
        var edge = plainVariant(ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(hatch, "_edge", new TextureMapping().put(TextureSlot.SIDE, plating).put(TextureSlot.TOP, edging).put(TextureSlot.BOTTOM, edging), generator.modelOutput));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(hatch).with(PropertyDispatch.initial(UnderwayHatchBlock.FACING)
                .select(Direction.UP, plate).select(Direction.DOWN, plate).select(Direction.NORTH, edge).select(Direction.EAST, edge.with(BlockModelGenerators.Y_ROT_90))
                .select(Direction.SOUTH, edge.with(BlockModelGenerators.Y_ROT_180)).select(Direction.WEST, edge.with(BlockModelGenerators.Y_ROT_270))));
        generator.registerSimpleItemModel(hatch, ModelLocationUtils.getModelLocation(hatch));

        var embrasure = VoidHeartBlocks.UNDERWAY_EMBRASURE;
        var slit = ModelLocationUtils.getModelLocation(embrasure);
        generator.modelOutput.accept(slit, UnderwayPropModels::embrasure);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(embrasure).with(PropertyDispatch.initial(UnderwayEmbrasureBlock.AXIS)
                .select(Direction.Axis.Z, plainVariant(slit)).select(Direction.Axis.X, plainVariant(slit).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(embrasure, slit);
        for (var prop : UnderwayProp.values())
        {
            var block = VoidHeartBlocks.underwayProp(prop);
            var model = ModelLocationUtils.getModelLocation(block);
            generator.modelOutput.accept(model, () -> model(prop, Map.of()));
            if (UnderwayCellBlock.isCell(prop))
            {
                // Cooking, its cells and casings glow red-hot through every stage of its tell
                var hot = ModelLocationUtils.getModelLocation(block, "_hot");
                generator.modelOutput.accept(hot, () -> model(prop, HOT));
                var cook = PropertyDispatch.initial(UnderwayCellBlock.COOK).select(0, plainVariant(model));
                for (int stage = 1; stage <= UnderwayBalance.COOK_STAGES; stage++)
                    cook.select(stage, plainVariant(hot));
                generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(cook).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            }
            else if (UnderwayMainBlock.isMain(prop))
                main(generator, prop, block, model);
            else if (prop == UnderwayProp.ARROW_SIGN)
            {
                // Its arrow drawn the other way round for a way out to the reader's left
                var left = ModelLocationUtils.getModelLocation(block, "_left");
                generator.modelOutput.accept(left, () -> model(prop, Map.of("sign_arrow", new Glow("sign_arrow_left", 0))));
                generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(UnderwayArrowSignBlock.POINT)
                        .select(UnderwayArrowSignBlock.Point.RIGHT, plainVariant(model)).select(UnderwayArrowSignBlock.Point.LEFT, plainVariant(left)))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            }
            else
                generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(model)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            generator.registerSimpleItemModel(block, model);
        }
    }

    /**
     * A length of steam main: the same at rest, under pressure, spent or shut. Struck, it jolts a pixel along its run and back, its gauge spinning; burst, its pipe is torn open with its lips
     * peeled back.
     */
    private static void main(BlockModelGenerators generator, UnderwayProp prop, Block block, Identifier model)
    {
        var spinning = prop == UnderwayProp.MAIN_GAUGE ? Map.of("dials", new Glow("main_dial_spin", 0)) : Map.<String, Glow>of();
        var tell = model;
        if (prop == UnderwayProp.MAIN_GAUGE)
        {
            tell = ModelLocationUtils.getModelLocation(block, "_tell");
            generator.modelOutput.accept(tell, () -> model(prop.boxes(), spinning, 0));
        }
        var shake = ModelLocationUtils.getModelLocation(block, "_shake");
        generator.modelOutput.accept(shake, () -> model(prop.boxes(), spinning, 1));
        var burst = ModelLocationUtils.getModelLocation(block, "_burst");
        generator.modelOutput.accept(burst, () -> model(torn(prop), Map.of(), 0));
        var pressure = PropertyDispatch.initial(UnderwayMainBlock.PRESSURE);
        for (var state : UnderwayMainBlock.Pressure.values())
        {
            pressure.select(state, plainVariant(switch (state)
            {
                case TELL -> tell;
                case SHAKE -> shake;
                case BURST -> burst;
                default -> model;
            }));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(pressure).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /** @return a main's boxes with its pipe torn open, a rent four pixels wide off its clamps and fittings, its lips bent back and a flap of it hanging */
    private static List<UnderwayPropBox> torn(UnderwayProp prop)
    {
        int rent = UnderwayMainBlock.rent(prop);
        var boxes = new ArrayList<UnderwayPropBox>();
        for (var box : prop.boxes())
        {
            if (!box.texture().equals("copper") || box.y0() != 9 || box.x1() <= rent || box.x0() >= rent + UnderwayMainBlock.RENT)
            {
                boxes.add(box);
                continue;
            }
            if (box.x0() < rent)
                boxes.add(new UnderwayPropBox(box.x0(), box.y0(), box.z0(), rent, box.y1(), box.z1(), box.texture(), List.of()));
            if (box.x1() > rent + UnderwayMainBlock.RENT)
                boxes.add(new UnderwayPropBox(rent + UnderwayMainBlock.RENT, box.y0(), box.z0(), box.x1(), box.y1(), box.z1(), box.texture(), List.of()));
        }
        boxes.add(new UnderwayPropBox(rent, 9, 10, rent + 1, 12, 16, "copper_dark", List.of()));
        boxes.add(new UnderwayPropBox(rent + UnderwayMainBlock.RENT - 1, 12, 10, rent + UnderwayMainBlock.RENT, 15, 16, "copper_dark", List.of()));
        boxes.add(new UnderwayPropBox(rent + 1, 7, 9, rent + 3, 9, 12, "copper_dark", List.of()));
        return boxes;
    }

    /**
     * Every tile of a temple's mosaic, whole and chipped, each a cube showing its own piece of the picture, and the bed left where tiles fell. The door's tiles
     * also come with the wraith ink left on them laid over, fresh or faded; any other tile shows no ink whatever its state says. Its item shows the tile at the
     * picture's heart.
     */
    private static void mosaic(BlockModelGenerators generator)
    {
        var mosaic = VoidHeartBlocks.UNDERWAY_MOSAIC;
        var dispatch = PropertyDispatch.initial(UnderwayMosaicBlock.TILE, UnderwayMosaicBlock.CHIPPED, UnderwayMosaicBlock.INK);
        Identifier icon = null;
        for (int tile = 0; tile < UnderwayMosaicBlock.TILES; tile++)
        {
            for (boolean chipped : new boolean[] { false, true })
            {
                var name = "_" + tile + (chipped ? "_chipped" : "");
                var texture = new Material(Identifier.parse(TEXTURES + "mosaic/tile" + name));
                var model = ModelTemplates.CUBE_ALL.createWithSuffix(mosaic, name, TextureMapping.cube(texture), generator.modelOutput);
                for (var ink : UnderwayMosaicBlock.Ink.values())
                {
                    if (ink == UnderwayMosaicBlock.Ink.NONE || !MosaicDoor.holdsTile(tile))
                    {
                        dispatch.select(tile, chipped, ink, plainVariant(model));
                        continue;
                    }
                    var suffix = ink == UnderwayMosaicBlock.Ink.FADED ? "_faded" : "";
                    var inkTexture = new Material(Identifier.parse(TEXTURES + "mosaic/ink_" + tile + suffix));
                    var inked = MOSAIC_INKED.createWithSuffix(mosaic, name + "_ink" + suffix, new TextureMapping().put(TextureSlot.ALL, texture).put(MOSAIC_INK, inkTexture),
                            generator.modelOutput);
                    dispatch.select(tile, chipped, ink, plainVariant(inked));
                }
                if (tile == MOSAIC_ICON && !chipped)
                    icon = model;
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(mosaic).with(dispatch));
        generator.registerSimpleItemModel(mosaic, icon);
        cube(generator, VoidHeartBlocks.UNDERWAY_MOSAIC_BED, "mosaic_bed");
    }

    private static void cube(BlockModelGenerators generator, Block block, String texture)
    {
        var model = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(new Material(Identifier.parse(TEXTURES + texture))), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    /** A surge door: each block shows its own piece of the door's face toward the gallery, dark steel elsewhere, and its gauge spins while it bursts. */
    private static void surgeDoor(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.UNDERWAY_SURGE_DOOR;
        var dispatch = PropertyDispatch.initial(UnderwaySurgeDoorBlock.LEAF, UnderwaySurgeDoorBlock.ROW, UnderwaySurgeDoorBlock.BURSTING);
        Identifier item = null;
        for (int leaf = 0; leaf <= 1; leaf++)
        {
            for (int row = 0; row <= 2; row++)
            {
                String suffix = "_leaf" + leaf + "_row" + row;
                var still = doorFace(generator, block, suffix, "surge_door" + suffix);
                boolean gauge = leaf == 0 && row == UnderwaySurgeDoorBlock.GAUGE_ROW;
                var bursting = gauge ? doorFace(generator, block, "_gauge_spin", "surge_door_gauge_spin") : still;
                dispatch.select(leaf, row, false, plainVariant(still)).select(leaf, row, true, plainVariant(bursting));
                if (gauge)
                    item = still;
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, item);
    }

    private static Identifier doorFace(BlockModelGenerators generator, Block block, String suffix, String texture)
    {
        var front = new Material(Identifier.parse(TEXTURES + texture));
        var side = new Material(Identifier.parse(TEXTURES + "steel_dark"));
        var textures = new TextureMapping().put(TextureSlot.PARTICLE, front).put(TextureSlot.NORTH, front).put(TextureSlot.SOUTH, side).put(TextureSlot.EAST, side)
                .put(TextureSlot.WEST, side).put(TextureSlot.UP, side).put(TextureSlot.DOWN, side);
        return ModelTemplates.CUBE.createWithSuffix(block, suffix, textures, generator.modelOutput);
    }

    /** A block whose band runs along its axis on the four faces around it, with plain ends. */
    private static void banded(BlockModelGenerators generator, Block block, String side, String end)
    {
        var textures = TextureMapping.column(new Material(Identifier.parse(TEXTURES + side)), new Material(Identifier.parse(TEXTURES + end)));
        var upright = ModelTemplates.CUBE_COLUMN.create(block, textures, generator.modelOutput);
        var lying = ModelTemplates.CUBE_COLUMN_HORIZONTAL.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createRotatedPillarWithHorizontalVariant(block, plainVariant(upright), plainVariant(lying)));
        generator.registerSimpleItemModel(block, upright);
    }

    /** A track lying flat, drawn along z and turned for x. */
    private static void track(BlockModelGenerators generator, Block block, String texture)
    {
        var model = ModelTemplates.RAIL_FLAT.create(block, TextureMapping.rail(new Material(Identifier.parse(TEXTURES + texture))), generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(UnderwayTrackBlock.AXIS)
                .select(Direction.Axis.Z, plainVariant(model)).select(Direction.Axis.X, plainVariant(model).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(block, model);
    }

    /** A block of armour around a slit looked through along z. */
    private static JsonObject embrasure()
    {
        int bottom = UnderwayEmbrasureBlock.SLIT_BOTTOM;
        int top = UnderwayEmbrasureBlock.SLIT_TOP;
        int jamb = UnderwayEmbrasureBlock.JAMB;
        int[][] boxes = { { 0, 0, 0, 16, bottom, 16 }, { 0, top, 0, 16, 16, 16 }, { 0, bottom, 0, jamb, top, 16 }, { 16 - jamb, bottom, 0, 16, top, 16 } };
        var elements = new JsonArray();
        for (int[] box : boxes)
        {
            var faces = new JsonObject();
            for (var side : SIDES.values())
                faces.add(side, face("plate"));
            var element = new JsonObject();
            element.add("from", vector(box[0], box[1], box[2]));
            element.add("to", vector(box[3], box[4], box[5]));
            element.add("faces", faces);
            elements.add(element);
        }
        var textures = new JsonObject();
        textures.addProperty("particle", TEXTURES + "copper");
        textures.addProperty("plate", TEXTURES + "copper");
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * Faces without a corner of their own get none written, which draws the texture where the box stands in the block.
     *
     * @param swaps textures drawn in place of others, each with the light it glows at
     */
    private static JsonObject model(UnderwayProp prop, Map<String, Glow> swaps)
    {
        return model(prop.boxes(), swaps, 0);
    }

    /** @param shift how far along its run, east in its model, every box is moved */
    private static JsonObject model(List<UnderwayPropBox> boxes, Map<String, Glow> swaps, int shift)
    {
        var used = new TreeSet<String>();
        var elements = new JsonArray();
        for (var box : boxes)
        {
            var glow = swaps.get(box.texture());
            var texture = glow != null ? glow.texture() : box.texture();
            used.add(texture);
            var faces = new JsonObject();
            for (var side : SIDES.values())
                faces.add(side, face(texture));
            for (var face : box.faces())
            {
                var shown = swaps.containsKey(face.texture()) ? swaps.get(face.texture()).texture() : face.texture();
                used.add(shown);
                var json = face(shown);
                var uv = new JsonArray();
                uv.add(face.u());
                uv.add(face.v());
                uv.add(face.u() + box.faceWidth(face.side()));
                uv.add(face.v() + box.faceHeight(face.side()));
                json.add("uv", uv);
                faces.add(SIDES.get(face.side()), json);
            }
            var element = new JsonObject();
            element.add("from", vector(box.x0() + shift, box.y0(), box.z0()));
            element.add("to", vector(box.x1() + shift, box.y1(), box.z1()));
            element.add("faces", faces);
            if (glow != null && glow.light() > 0)
                element.addProperty("light_emission", glow.light());
            elements.add(element);
        }

        var textures = new JsonObject();
        textures.addProperty("particle", TEXTURES + boxes.getFirst().texture());
        for (var name : used)
            textures.addProperty(name, TEXTURES + name);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject face(String texture)
    {
        var face = new JsonObject();
        face.addProperty("texture", "#" + texture);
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
}
