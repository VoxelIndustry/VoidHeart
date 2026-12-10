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
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadPlateBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeBlock;
import net.voxelindustry.voidheart.common.content.daedalus.FlightTurntableBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.StackEndBlock;
import net.voxelindustry.voidheart.common.content.daedalus.StackRailBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle;

import java.util.EnumMap;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Daedalus's hazards. Its bulkheads, drawn by {@code .claude/tools/bulkhead_textures.lua}: the geared lintel, whose lamp burns, dims and goes dark
 * with its phase on both faces of the doorway and along its slot, and the plate it lets down, a slab across the way through. Its cisterns' intakes,
 * drawn by {@code .claude/tools/intake_textures.lua}, whose grate glows as it stirs and draws. Its warrens' speaking horns, drawn by
 * {@code .claude/tools/horn_textures.lua}, whose throats glow as they sound. Its archives' rolling stacks, drawn by {@code .claude/tools/stack_textures.lua}:
 * the rails under a bay and its carriages' ends, the crank wheel and label holder each split over two blocks. Its stairwells' flight turntables, drawn by
 * {@code .claude/tools/flight_textures.lua}.
 */
final class DaedalusHazardModels
{
    private static final String BLOCKS = MODID + ":block/";

    private DaedalusHazardModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        lintel(generator);
        plate(generator);
        intake(generator);
        horn(generator);
        collar(generator);
        stackRail(generator);
        stackEnd(generator);
        turntable(generator);
    }

    /**
     * A quarter of a stairwell's flight turntable: on top a quarter of its bronze ring, whose middle lies at the north-west quarter's south-east corner,
     * so each quarter is the same model turned round; on its sides the geared band of its rim.
     */
    private static void turntable(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.FLIGHT_TURNTABLE;
        var textures = new TextureMapping()
                .put(TextureSlot.TOP, new Material(Identifier.parse(BLOCKS + "flight_turntable_top")))
                .put(TextureSlot.SIDE, new Material(Identifier.parse(BLOCKS + "flight_turntable_side")))
                .put(TextureSlot.BOTTOM, new Material(Identifier.parse(BLOCKS + "voidstone_polished")));
        var id = ModelTemplates.CUBE_BOTTOM_TOP.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(FlightTurntableBlock.LEAD).generate(lead -> plainVariant(id)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /** The archive's small floor tiles with a rail set in them, running north to south unturned. */
    private static void stackRail(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.STACK_RAIL;
        var floor = new Material(Identifier.parse(BLOCKS + "voidstone_tile_small"));
        var textures = new TextureMapping()
                .put(TextureSlot.TOP, new Material(Identifier.parse(BLOCKS + "stack_rail_top")))
                .put(TextureSlot.SIDE, floor)
                .put(TextureSlot.BOTTOM, floor);
        var id = ModelTemplates.CUBE_BOTTOM_TOP.create(block, textures, generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(StackRailBlock.AXIS).generate(axis ->
                        axis == Direction.Axis.Z ? plainVariant(id) : plainVariant(id).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(block, id);
    }

    /** A panel of polished voidstone facing out of the carriage's end, with its half of the wheel or label holder when it has one. */
    private static void stackEnd(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.STACK_END;
        var stone = new Material(Identifier.parse(BLOCKS + "voidstone_polished"));
        var models = new EnumMap<StackEndBlock.Part, Identifier>(StackEndBlock.Part.class);
        for (var part : StackEndBlock.Part.values())
        {
            var suffix = part == StackEndBlock.Part.PLAIN ? "" : "_" + part.getSerializedName();
            var textures = new TextureMapping()
                    .put(TextureSlot.FRONT, new Material(Identifier.parse(BLOCKS + "stack_end" + suffix)))
                    .put(TextureSlot.SIDE, stone)
                    .put(TextureSlot.TOP, stone);
            models.put(part, ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, suffix, textures, generator.modelOutput));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(StackEndBlock.PART).generate(part -> plainVariant(models.get(part))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, models.get(StackEndBlock.Part.WHEEL_LEFT));
    }

    /** A block of the gallery's column with a copper band round it, its coils glinting as it charges and blazing as it arcs. */
    private static void collar(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.ARC_COLLAR;
        var models = new EnumMap<ArcCycle.Phase, Identifier>(ArcCycle.Phase.class);
        for (var phase : ArcCycle.Phase.values())
        {
            var suffix = phase == ArcCycle.Phase.REST ? "" : "_" + phase.getSerializedName();
            var textures = new TextureMapping()
                    .put(TextureSlot.SIDE, new Material(Identifier.parse(BLOCKS + "arc_collar_side" + suffix)))
                    .put(TextureSlot.END, new Material(Identifier.parse(BLOCKS + "voidstone_pillar_top")));
            models.put(phase, ModelTemplates.CUBE_COLUMN.createWithSuffix(block, suffix, textures, generator.modelOutput));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(ArcCollarBlock.PHASE).generate(phase -> plainVariant(models.get(phase)))));
        generator.registerSimpleItemModel(block, models.get(ArcCycle.Phase.REST));
    }

    /** A block of the warren's voidstone with the horn's mouth on its front, its throat lit while it sounds. */
    private static void horn(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.SPEAKING_HORN;
        var quiet = hornModel(generator, block, "");
        var sounding = hornModel(generator, block, "_sounding");
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(SpeakingHornBlock.SOUNDING).generate(on -> plainVariant(on ? sounding : quiet)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, quiet);
    }

    private static Identifier hornModel(BlockModelGenerators generator, net.minecraft.world.level.block.Block block, String suffix)
    {
        var stone = new Material(Identifier.parse(BLOCKS + "voidstone"));
        var textures = new TextureMapping()
                .put(TextureSlot.FRONT, new Material(Identifier.parse(BLOCKS + "speaking_horn_front" + suffix)))
                .put(TextureSlot.SIDE, stone)
                .put(TextureSlot.TOP, stone);
        return ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, suffix, textures, generator.modelOutput);
    }

    /** A block of stone with the grate on top, dark at rest. */
    private static void intake(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.CISTERN_INTAKE;
        var models = new EnumMap<IntakeCycle.Phase, Identifier>(IntakeCycle.Phase.class);
        for (var phase : IntakeCycle.Phase.values())
        {
            var top = phase == IntakeCycle.Phase.REST ? "" : "_" + phase.getSerializedName();
            var textures = new TextureMapping()
                    .put(TextureSlot.TOP, new Material(Identifier.parse(BLOCKS + "cistern_intake_top" + top)))
                    .put(TextureSlot.SIDE, new Material(Identifier.parse(BLOCKS + "cistern_intake_side")))
                    .put(TextureSlot.BOTTOM, new Material(Identifier.parse(BLOCKS + "cistern_intake_side")));
            models.put(phase, ModelTemplates.CUBE_BOTTOM_TOP.createWithSuffix(block, top, textures, generator.modelOutput));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(CisternIntakeBlock.PHASE).generate(phase -> plainVariant(models.get(phase)))));
        generator.registerSimpleItemModel(block, models.get(IntakeCycle.Phase.REST));
    }

    /** Facing north, its gears show on its north and south faces, the ways through the doorway, and the plate's slot runs across its bottom. */
    private static void lintel(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.BULKHEAD_LINTEL;
        var models = new EnumMap<BulkheadLintelBlock.Phase, Identifier>(BulkheadLintelBlock.Phase.class);
        for (var lamp : new String[] { "lit", "dim", "dark" })
        {
            var id = ModelLocationUtils.getModelLocation(block, lamp.equals("lit") ? "" : "_" + lamp);
            generator.modelOutput.accept(id, () ->
            {
                var textures = new JsonObject();
                textures.addProperty("particle", BLOCKS + "bulkhead_lintel_side");
                textures.addProperty("front", BLOCKS + "bulkhead_lintel_front_" + lamp);
                textures.addProperty("side", BLOCKS + "bulkhead_lintel_side");
                textures.addProperty("bottom", BLOCKS + "bulkhead_lintel_bottom_" + lamp);
                var faces = new JsonObject();
                faces.add("north", face("#front", "north"));
                faces.add("south", face("#front", "south"));
                faces.add("east", face("#side", "east"));
                faces.add("west", face("#side", "west"));
                faces.add("up", face("#side", "up"));
                faces.add("down", face("#bottom", "down"));
                var elements = new JsonArray();
                elements.add(element(0, 0, 0, 16, 16, 16, faces));
                return model(textures, elements);
            });
            switch (lamp)
            {
                case "lit" -> models.put(BulkheadLintelBlock.Phase.OPEN, id);
                case "dim" -> models.put(BulkheadLintelBlock.Phase.WARNING, id);
                default ->
                {
                    models.put(BulkheadLintelBlock.Phase.MOVING, id);
                    models.put(BulkheadLintelBlock.Phase.SHUT, id);
                }
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BulkheadLintelBlock.PHASE).generate(phase -> plainVariant(models.get(phase))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, models.get(BulkheadLintelBlock.Phase.OPEN));
    }

    /** Half a block thick across the way through, its banded face to both sides; across X it is the same turned a quarter. */
    private static void plate(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.BULKHEAD_PLATE;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "bulkhead_plate");
            textures.addProperty("plate", BLOCKS + "bulkhead_plate");
            textures.addProperty("edge", BLOCKS + "bulkhead_plate_edge");
            var faces = new JsonObject();
            faces.add("north", uv("#plate", 0, 0, 16, 16, null));
            faces.add("south", uv("#plate", 0, 0, 16, 16, null));
            faces.add("east", uv("#edge", 4, 0, 12, 16, "east"));
            faces.add("west", uv("#edge", 4, 0, 12, 16, "west"));
            // The edge is drawn as a standing strip, so it is turned a quarter to lie along the top and bottom
            faces.add("up", turned(uv("#edge", 4, 0, 12, 16, "up")));
            faces.add("down", turned(uv("#edge", 4, 0, 12, 16, "down")));
            var elements = new JsonArray();
            elements.add(element(0, 0, 4, 16, 16, 12, faces));
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(BulkheadPlateBlock.AXIS).generate(axis ->
                        axis == Direction.Axis.Z ? plainVariant(id) : plainVariant(id).with(BlockModelGenerators.Y_ROT_90))));
        generator.registerSimpleItemModel(block, id);
    }

    private static JsonObject element(int x0, int y0, int z0, int x1, int y1, int z1, JsonObject faces)
    {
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

    private static JsonObject uv(String texture, int u0, int v0, int u1, int v1, String cullface)
    {
        var face = new JsonObject();
        face.add("uv", array(u0, v0, u1, v1));
        face.addProperty("texture", texture);
        if (cullface != null)
            face.addProperty("cullface", cullface);
        return face;
    }

    private static JsonObject turned(JsonObject face)
    {
        face.addProperty("rotation", 90);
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
}
