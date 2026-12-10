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
import net.voxelindustry.voidheart.common.content.daedalus.CatalogueDrawerBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelBlock;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadPlateBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeBlock;
import net.voxelindustry.voidheart.common.content.daedalus.FlightTurntableBlock;
import net.voxelindustry.voidheart.common.content.daedalus.ConductorCoilBlock;
import net.voxelindustry.voidheart.common.content.daedalus.CrierBellBlock;
import net.voxelindustry.voidheart.common.content.daedalus.IngrownKnotBlock;
import net.voxelindustry.voidheart.common.content.daedalus.PendulumEyeBlock;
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
 * {@code .claude/tools/flight_textures.lua}. The Ingrown's ridge, the Writhing's own living stone, and its knot, a warden's trophy; the Conductor's coil and the Crier's
 * bell-mouth, trophies too, and the Pendulum's eye.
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
        ingrownRidge(generator);
        ingrownKnot(generator);
        conductorCoil(generator);
        crierBell(generator);
        diverHelmet(generator);
        catalogueDrawer(generator);
        registrarLedger(generator);
        pendulumEye(generator);
    }

    /** The living stone of the Writhing's walls, turned at random as they are. */
    private static void ingrownRidge(BlockModelGenerators generator)
    {
        var stone = Identifier.parse(BLOCKS + "voidstone_writhing");
        generator.createRotatedVariantBlock(VoidHeartBlocks.INGROWN_RIDGE, stone);
        generator.registerSimpleItemModel(VoidHeartBlocks.INGROWN_RIDGE, stone);
    }

    /**
     * A gnarl of three lumps of living stone, each set a little off the one under it, drawn by {@code .claude/tools/ingrown_textures.lua}: still, and
     * stirring while someone stands near.
     */
    private static void ingrownKnot(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.INGROWN_KNOT;
        var still = knotModel(generator, "");
        var stirring = knotModel(generator, "_rippling");
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(IngrownKnotBlock.RIPPLING).generate(on -> plainVariant(on ? stirring : still)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, still);
    }

    private static Identifier knotModel(BlockModelGenerators generator, String suffix)
    {
        var id = ModelLocationUtils.getModelLocation(VoidHeartBlocks.INGROWN_KNOT, suffix);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "ingrown_knot" + suffix);
            textures.addProperty("stone", BLOCKS + "ingrown_knot" + suffix);
            var elements = new JsonArray();
            elements.add(element(2, 0, 3, 14, 6, 14, allFaces("#stone", "down")));
            elements.add(element(3, 6, 2, 12, 10, 12, allFaces("#stone", null)));
            elements.add(element(7, 10, 5, 12, 13, 10, allFaces("#stone", null)));
            return model(textures, elements);
        });
        return id;
    }

    /**
     * A copper winding on a voidstone foot under a gilt ring and finial, drawn by {@code .claude/tools/conductor_textures.lua}: dull, and with blue glints
     * in its turns while it is powered.
     */
    private static void conductorCoil(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.CONDUCTOR_COIL;
        var dull = coilModel(generator, "");
        var lit = coilModel(generator, "_lit");
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(ConductorCoilBlock.POWERED).generate(on -> plainVariant(on ? lit : dull)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, dull);
    }

    private static Identifier coilModel(BlockModelGenerators generator, String suffix)
    {
        var id = ModelLocationUtils.getModelLocation(VoidHeartBlocks.CONDUCTOR_COIL, suffix);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "conductor_coil" + suffix);
            textures.addProperty("coil", BLOCKS + "conductor_coil" + suffix);
            textures.addProperty("foot", BLOCKS + "voidstone_polished");
            var elements = new JsonArray();
            elements.add(element(3, 0, 3, 13, 3, 13, allFaces("#foot", "down")));
            elements.add(element(4, 3, 4, 12, 12, 12, boxFaces("#coil", new int[] { 0, 0, 8, 9 }, new int[] { 8, 0, 16, 8 })));
            elements.add(element(5, 12, 5, 11, 13, 11, boxFaces("#coil", new int[] { 0, 9, 6, 10 }, new int[] { 0, 10, 6, 16 })));
            elements.add(element(7, 13, 7, 9, 16, 9, boxFaces("#coil", new int[] { 6, 9, 8, 12 }, new int[] { 8, 8, 10, 10 })));
            return model(textures, elements);
        });
        return id;
    }

    /**
     * A brass bell-mouth on a voidstone foot, its mouth to the north, drawn by {@code .claude/tools/crier_textures.lua}: dark in its throat, and lit violet
     * there while it is powered.
     */
    private static void crierBell(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.CRIER_BELL;
        var quiet = bellModel(generator, "");
        var lit = bellModel(generator, "_lit");
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(CrierBellBlock.POWERED).generate(on -> plainVariant(on ? lit : quiet)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, quiet);
    }

    private static Identifier bellModel(BlockModelGenerators generator, String suffix)
    {
        var id = ModelLocationUtils.getModelLocation(VoidHeartBlocks.CRIER_BELL, suffix);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "crier_bell");
            textures.addProperty("brass", BLOCKS + "crier_bell");
            textures.addProperty("mouth", BLOCKS + "crier_bell_mouth" + suffix);
            textures.addProperty("foot", BLOCKS + "voidstone_polished");
            var elements = new JsonArray();
            elements.add(element(4, 0, 4, 12, 2, 12, allFaces("#foot", "down")));
            elements.add(element(7, 2, 7, 9, 6, 9, allFaces("#brass", null)));
            var throat = allFaces("#brass", null);
            throat.remove("north");
            elements.add(element(5, 6, 5, 11, 11, 10, throat));
            var flare = allFaces("#brass", null);
            flare.remove("north");
            elements.add(element(3, 4, 2, 13, 14, 5, flare));
            var rim = allFaces("#brass", null);
            rim.getAsJsonObject("north").addProperty("texture", "#mouth");
            elements.add(element(2, 3, 1, 14, 15, 2, rim));
            return model(textures, elements);
        });
        return id;
    }

    /**
     * A brass diving helmet on its collar, its front porthole to the north and one to each side, a valve on top and the hose's coupling at its back, drawn
     * by {@code .claude/tools/diver_textures.lua}. Faces pressed against the dome are left out.
     */
    private static void diverHelmet(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.DIVER_HELMET;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "diver_helmet");
            textures.addProperty("brass", BLOCKS + "diver_helmet");
            textures.addProperty("collar", BLOCKS + "diver_helmet_collar");
            textures.addProperty("glass", BLOCKS + "diver_helmet_porthole");
            var elements = new JsonArray();
            elements.add(element(2, 0, 2, 14, 2, 14, allFaces("#collar", "down")));
            var dome = allFaces("#brass", null);
            dome.remove("down");
            elements.add(element(3, 2, 3, 13, 12, 13, dome));
            var valve = allFaces("#collar", null);
            valve.remove("down");
            elements.add(element(7, 12, 7, 9, 14, 9, valve));
            elements.add(element(5, 4, 2, 11, 10, 3, porthole("north", "south")));
            elements.add(element(13, 4, 5, 14, 10, 11, porthole("east", "west")));
            elements.add(element(2, 4, 5, 3, 10, 11, porthole("west", "east")));
            var coupling = allFaces("#collar", null);
            coupling.remove("north");
            elements.add(element(6, 6, 13, 10, 9, 14, coupling));
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * A block of the archive's polished voidstone with a catalogue drawer in its front, a bronze label holder standing out of the drawer's face over its
     * pull, drawn by {@code .claude/tools/registrar_textures.lua}. Filled, the label burns; sprung open, the drawer stands pulled out of its slot over the
     * cards inside.
     */
    private static void catalogueDrawer(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.CATALOGUE_DRAWER;
        var models = new EnumMap<CatalogueDrawerBlock.Contents, Identifier>(CatalogueDrawerBlock.Contents.class);
        for (var contents : CatalogueDrawerBlock.Contents.values())
        {
            var suffix = contents == CatalogueDrawerBlock.Contents.EMPTY ? "" : "_" + contents.getSerializedName();
            var id = ModelLocationUtils.getModelLocation(block, suffix);
            boolean open = contents == CatalogueDrawerBlock.Contents.OPEN;
            boolean lit = contents == CatalogueDrawerBlock.Contents.FILLED;
            generator.modelOutput.accept(id, () ->
            {
                var textures = new JsonObject();
                textures.addProperty("particle", BLOCKS + "voidstone_polished");
                textures.addProperty("stone", BLOCKS + "voidstone_polished");
                textures.addProperty("front", BLOCKS + (open ? "catalogue_drawer_front_open" : "catalogue_drawer_front"));
                textures.addProperty("drawer", BLOCKS + "catalogue_drawer_front");
                textures.addProperty("label", BLOCKS + "catalogue_drawer_label");
                textures.addProperty("inside", BLOCKS + "catalogue_drawer_inside");
                var elements = new JsonArray();
                var cube = new JsonObject();
                for (var side : new String[] { "north", "south", "east", "west", "up", "down" })
                    cube.add(side, face(side.equals("north") ? "#front" : "#stone", side));
                elements.add(element(0, 0, 0, 16, 16, 16, cube));
                // Pulled out, the drawer's face stands six pixels before the wall's
                int out = open ? -6 : 0;
                if (open)
                {
                    var drawer = new JsonObject();
                    drawer.add("north", uv("#drawer", 3, 5, 13, 11, null));
                    drawer.add("up", uv("#inside", 3, 0, 13, 6, null));
                    drawer.add("down", uv("#inside", 3, 10, 13, 16, null));
                    drawer.add("east", uv("#inside", 0, 10, 6, 16, null));
                    drawer.add("west", uv("#inside", 0, 10, 6, 16, null));
                    elements.add(element(3, 5, out, 13, 11, 0, drawer));
                }
                var holder = new JsonObject();
                holder.add("north", uv("#label", 0, lit ? 4 : 0, 4, lit ? 6 : 2, null));
                holder.add("up", uv("#label", 8, 0, 12, 1, null));
                holder.add("down", uv("#label", 8, 0, 12, 1, null));
                holder.add("east", uv("#label", 8, 0, 9, 2, null));
                holder.add("west", uv("#label", 8, 0, 9, 2, null));
                var label = element(6, 8, out - 1, 10, 10, out, holder);
                if (lit)
                    label.addProperty("light_emission", 12);
                elements.add(label);
                var json = model(textures, elements);
                // The pulled drawer stands set back from its block's faces, where ambient occlusion takes the wall round it for shadow and blackens it
                if (open)
                    json.addProperty("ambientocclusion", false);
                return json;
            });
            models.put(contents, id);
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(CatalogueDrawerBlock.CONTENTS).generate(contents -> plainVariant(models.get(contents))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, models.get(CatalogueDrawerBlock.Contents.EMPTY));
    }

    /**
     * The Registrar's ledger lying shut, its spine to the west, and its brass stamp standing at its east, drawn by
     * {@code .claude/tools/registrar_textures.lua}.
     */
    private static void registrarLedger(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.REGISTRAR_LEDGER;
        var id = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "registrar_ledger");
            textures.addProperty("ledger", BLOCKS + "registrar_ledger");
            textures.addProperty("stamp", BLOCKS + "registrar_stamp");
            var elements = new JsonArray();
            var book = new JsonObject();
            book.add("up", uv("#ledger", 0, 0, 10, 10, null));
            book.add("down", uv("#ledger", 0, 0, 10, 10, "down"));
            book.add("north", uv("#ledger", 0, 10, 10, 14, null));
            book.add("south", uv("#ledger", 0, 10, 10, 14, null));
            book.add("east", uv("#ledger", 0, 10, 10, 14, null));
            book.add("west", turned(uv("#ledger", 10, 0, 14, 10, null)));
            elements.add(element(1, 0, 3, 11, 4, 13, book));
            var foot = new JsonObject();
            foot.add("up", uv("#stamp", 0, 0, 4, 4, null));
            foot.add("down", uv("#stamp", 0, 0, 4, 4, "down"));
            for (var side : new String[] { "north", "south", "east" })
                foot.add(side, uv("#stamp", 0, 4, 4, 6, null));
            elements.add(element(11, 0, 5, 15, 2, 9, foot));
            var stem = new JsonObject();
            for (var side : new String[] { "north", "south", "east", "west" })
                stem.add(side, uv("#stamp", 4, 0, 6, 3, null));
            elements.add(element(12, 2, 6, 14, 5, 8, stem));
            var knob = new JsonObject();
            knob.add("up", uv("#stamp", 8, 0, 12, 4, null));
            knob.add("down", uv("#stamp", 8, 0, 12, 4, null));
            for (var side : new String[] { "north", "south", "east", "west" })
                knob.add(side, uv("#stamp", 8, 4, 12, 6, null));
            elements.add(element(11, 5, 5, 15, 7, 9, knob));
            return model(textures, elements);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(id)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, id);
    }

    /**
     * The Pendulum's eye in the stub of its bob, standing on its point with the chain's last link in its crown, the eye to the north, drawn by
     * {@code .claude/tools/pendulum_textures.lua}: shut under its bronze lid, and open on its ember while it is powered.
     */
    private static void pendulumEye(BlockModelGenerators generator)
    {
        var block = VoidHeartBlocks.PENDULUM_EYE;
        var shut = pendulumEyeModel(generator, false);
        var open = pendulumEyeModel(generator, true);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block)
                .with(PropertyDispatch.initial(PendulumEyeBlock.POWERED).generate(on -> plainVariant(on ? open : shut)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        generator.registerSimpleItemModel(block, shut);
    }

    private static Identifier pendulumEyeModel(BlockModelGenerators generator, boolean open)
    {
        var id = ModelLocationUtils.getModelLocation(VoidHeartBlocks.PENDULUM_EYE, open ? "_open" : "");
        generator.modelOutput.accept(id, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", BLOCKS + "pendulum_eye");
            textures.addProperty("eye", BLOCKS + "pendulum_eye");
            var elements = new JsonArray();
            var point = new JsonObject();
            for (var side : new String[] { "north", "south", "east", "west" })
                point.add(side, uv("#eye", 0, 9, 4, 11, null));
            point.add("down", uv("#eye", 0, 11, 4, 15, "down"));
            elements.add(element(6, 0, 6, 10, 2, 10, point));
            var body = new JsonObject();
            body.add("north", uv("#eye", 0, 0, 8, 9, null));
            body.add("south", uv("#eye", 0, 0, 8, 9, null));
            body.add("east", uv("#eye", 1, 0, 7, 9, null));
            body.add("west", uv("#eye", 1, 0, 7, 9, null));
            body.add("up", uv("#eye", 8, 0, 16, 6, null));
            body.add("down", uv("#eye", 8, 0, 16, 6, null));
            elements.add(element(4, 2, 5, 12, 11, 11, body));
            var cap = new JsonObject();
            for (var side : new String[] { "north", "south" })
                cap.add(side, uv("#eye", 8, 6, 14, 8, null));
            for (var side : new String[] { "east", "west" })
                cap.add(side, uv("#eye", 9, 6, 13, 8, null));
            cap.add("up", uv("#eye", 8, 8, 14, 12, null));
            elements.add(element(5, 11, 6, 11, 13, 10, cap));
            var link = new JsonObject();
            for (var side : new String[] { "north", "south", "east", "west" })
                link.add(side, uv("#eye", 4, 9, 6, 12, null));
            link.add("up", uv("#eye", 4, 12, 6, 14, "up"));
            elements.add(element(7, 13, 7, 9, 16, 9, link));
            var eye = new JsonObject();
            eye.add("north", open ? uv("#eye", 12, 12, 16, 16, null) : uv("#eye", 8, 12, 12, 16, null));
            eye.add("east", uv("#eye", 6, 9, 7, 13, null));
            eye.add("west", uv("#eye", 6, 9, 7, 13, null));
            eye.add("up", turned(uv("#eye", 6, 9, 7, 13, null)));
            eye.add("down", turned(uv("#eye", 6, 9, 7, 13, null)));
            var lens = element(6, 5, 4, 10, 9, 5, eye);
            if (open)
                lens.addProperty("light_emission", 12);
            elements.add(lens);
            return model(textures, elements);
        });
        return id;
    }

    /** A porthole's ring standing out of the dome: its glass on the face looking out, none on the face pressed against the dome. */
    private static JsonObject porthole(String out, String against)
    {
        var faces = allFaces("#collar", null);
        faces.getAsJsonObject(out).addProperty("texture", "#glass");
        faces.remove(against);
        return faces;
    }

    /** Every face of a box from one texture, its four sides sharing one patch and its top and bottom another. */
    private static JsonObject boxFaces(String texture, int[] side, int[] end)
    {
        var faces = new JsonObject();
        for (var name : new String[] { "north", "south", "east", "west" })
            faces.add(name, uv(texture, side[0], side[1], side[2], side[3], null));
        faces.add("up", uv(texture, end[0], end[1], end[2], end[3], null));
        faces.add("down", uv(texture, end[0], end[1], end[2], end[3], null));
        return faces;
    }

    /** Every face of a box, each taking the texture where it lies in the block; only the bottom may be culled. */
    private static JsonObject allFaces(String texture, String bottomCull)
    {
        var faces = new JsonObject();
        for (var side : new String[] { "north", "south", "east", "west", "up" })
        {
            var face = new JsonObject();
            face.addProperty("texture", texture);
            faces.add(side, face);
        }
        var bottom = new JsonObject();
        bottom.addProperty("texture", texture);
        if (bottomCull != null)
            bottom.addProperty("cullface", bottomCull);
        faces.add("down", bottom);
        return faces;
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
