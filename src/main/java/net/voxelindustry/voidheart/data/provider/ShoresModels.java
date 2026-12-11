package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.BledAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.CoursedBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleNicheBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleReliefBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.KilnCrucibleBlock;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;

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
    /** The field canvas's plain variant, its ash-streaked one and its patched one, as {@code .claude/tools/shores_camp.lua} draws them. */
    private static final int[] CANVAS_WEIGHTS = { 10, 5, 1 };
    /** A pool's plain variants and its glossy one, as {@code .claude/tools/shores_weeping.lua} draws them. */
    private static final int[] POOL_WEIGHTS = { 4, 4, 1 };
    /** How often each of the coin drift's tops lies, each turned any of four ways. */
    private static final int[] DRIFT_WEIGHTS = { 4, 4, 2 };
    /** The Precentor's grille's upright bars, each its x from and to, and its crossbars, each its y from and to, every eight pixels so they run on. */
    private static final int[][] GRILLE_BARS      = { { 2, 5 }, { 10, 13 } };
    private static final int[][] GRILLE_CROSSBARS = { { 3, 5 }, { 11, 13 } };
    /** How far over the ground a pool's film lies, a tenth of a pixel as vanilla lays sculk veins. */
    private static final double POOL_LIFT   = 0.1;

    private ShoresModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        varied(generator, ShoresContent.BONE_SAND, "bone_sand", 10, 10, 3, 1);
        varied(generator, ShoresContent.BLACK_GLASS, "black_glass", 6, 6, 4, 2);
        varied(generator, ShoresContent.TIDE_GLASS, "tide_glass", 6, 6, 4, 2);
        tidePane(generator);
        varied(generator, ShoresContent.ASH_SOIL, "ash_soil", 10, 8, 4, 2);
        varied(generator, ShoresContent.SHORE_ROCK, "shore_rock", 8, 8, 5, 3);
        paleAshlar(generator);
        bledAshlar(generator);
        runeCutAshlar(generator);
        var flagstone = varied(generator, ShoresContent.PALE_FLAGSTONE, "pale_flagstone", 10, 8, 5, 3);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(ShoresContent.CITADEL_FLAGSTONE, flagstone));
        generator.registerSimpleItemModel(ShoresContent.CITADEL_FLAGSTONE, ModelLocationUtils.getModelLocation(ShoresContent.PALE_FLAGSTONE, "_0"));
        niche(generator);
        relief(generator);
        bloodPool(generator);
        kilnCrucible(generator);
        bloodVeil(generator);
        precentorGrille(generator);
        naveLamp(generator);
        tallyStone(generator);
        coinDrift(generator);
        sealedApparatus(generator);
        fieldCanvas(generator);
    }

    private static void fieldCanvas(BlockModelGenerators generator)
    {
        var full = varied(generator, ShoresContent.FIELD_CANVAS, "field_canvas", CANVAS_WEIGHTS);
        var cloth = texture("field_canvas_0");
        var faces = new TextureMapping().put(TextureSlot.SIDE, cloth).put(TextureSlot.TOP, cloth).put(TextureSlot.BOTTOM, cloth);

        var stairs = ShoresContent.FIELD_CANVAS_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), BlockModelGenerators.plainVariant(straight),
                BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);

        var slab = ShoresContent.FIELD_CANVAS_SLAB;
        var bottom = ModelTemplates.SLAB_BOTTOM.create(slab, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSlab(slab, BlockModelGenerators.plainVariant(bottom),
                BlockModelGenerators.plainVariant(ModelTemplates.SLAB_TOP.create(slab, faces, generator.modelOutput)), full));
        generator.registerSimpleItemModel(slab, bottom);
    }

    /** The apparatus draws itself from its foot's block entity, so its block only needs a texture for its dust and icon. */
    private static void sealedApparatus(BlockModelGenerators generator)
    {
        var block = ShoresContent.SEALED_APPARATUS;
        var particles = ModelTemplates.PARTICLE_ONLY.create(block, TextureMapping.particle(texture("sealed_apparatus")), generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(particles)));
        generator.registerSimpleItemModel(block, generator.createFlatItemModel(block.asItem(), texture("sealed_apparatus")));
    }

    /**
     * A tally stone: the hall's pale stone cut with tally marks on every side and dressed on its ends, its marks lit in full whatever the light round them
     * while it is lit, and only cut while it is dark.
     */
    private static void tallyStone(BlockModelGenerators generator)
    {
        var block = ShoresContent.TALLY_STONE;
        var dispatch = PropertyDispatch.initial(net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyStoneBlock.LIT);
        Identifier lit = null;
        for (boolean on : new boolean[] { false, true })
        {
            var model = ModelLocationUtils.getModelLocation(block, on ? "_lit" : "_dark");
            generator.modelOutput.accept(model, () -> tallyModel(on));
            dispatch.select(on, BlockModelGenerators.plainVariant(model));
            if (on)
                lit = model;
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, lit);
    }

    private static JsonObject tallyModel(boolean lit)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/tally_stone");
        textures.addProperty("face", MODID + ":block/shores/tally_stone");
        textures.addProperty("end", MODID + ":block/shores/pale_ashlar_c0_0");
        textures.addProperty("glow", MODID + ":block/shores/tally_stone_glow");

        var elements = new JsonArray();
        elements.add(cube(false));
        if (lit)
            elements.add(cube(true));
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** How tall a nave lamp's flame stands at each flame, in pixels, guttering to full; out, only its wick shows. */
    private static final int[] FLAME_HEIGHTS = { 0, 3, 6, 7, 8 };

    /**
     * A nave lamp: a cage of verdigrised bronze, a plate under four posts and a cap with a roof and finial, and inside it a wick and the flame its state
     * says, two crossed planes of {@code .claude/tools/shores_lamps.lua}'s flicker lit whatever the light round them. Out, only the wick shows.
     */
    private static void naveLamp(BlockModelGenerators generator)
    {
        var block = ShoresContent.NAVE_LAMP;
        var dispatch = PropertyDispatch.initial(net.voxelindustry.voidheart.common.content.shores.pilgrim.NaveLampBlock.FLAME);
        Identifier full = null;
        for (int flame = 0; flame < FLAME_HEIGHTS.length; flame++)
        {
            var model = ModelLocationUtils.getModelLocation(block, "_" + flame);
            int lit = flame;
            generator.modelOutput.accept(model, () -> lampModel(lit));
            dispatch.select(flame, BlockModelGenerators.plainVariant(model));
            full = model;
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, full);
    }

    private static JsonObject lampModel(int flame)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/nave_lamp_frame");
        textures.addProperty("frame", MODID + ":block/shores/nave_lamp_frame");
        textures.addProperty("wick", MODID + ":block/shores/nave_lamp_wick");
        if (flame > 0)
            textures.addProperty("flame", MODID + ":block/shores/nave_lamp_flame_" + flame);

        var elements = new JsonArray();
        elements.add(lampBox(decimals(3, 0, 3), decimals(13, 1, 13), "#frame"));
        for (int[] corner : new int[][] { { 3, 3 }, { 12, 3 }, { 3, 12 }, { 12, 12 } })
            elements.add(lampBox(decimals(corner[0], 1, corner[1]), decimals(corner[0] + 1, 10, corner[1] + 1), "#frame"));
        elements.add(lampBox(decimals(2.5, 10, 2.5), decimals(13.5, 11.5, 13.5), "#frame"));
        elements.add(lampBox(decimals(4.5, 11.5, 4.5), decimals(11.5, 13, 11.5), "#frame"));
        elements.add(lampBox(decimals(7, 13, 7), decimals(9, 15, 9), "#frame"));
        elements.add(lampBox(decimals(7.5, 1, 7.5), decimals(8.5, 2, 8.5), "#wick"));
        if (flame > 0)
        {
            int height = FLAME_HEIGHTS[flame];
            elements.add(flamePlane(true, height));
            elements.add(flamePlane(false, height));
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** A box of the lamp, every face of one texture laid by where the face lies in the block. */
    private static JsonObject lampBox(JsonArray from, JsonArray to, String texture)
    {
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            var json = new JsonObject();
            json.addProperty("texture", texture);
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);
        return element;
    }

    /** One of the flame's two crossed planes, turned an eighth about the block's middle, its bottom rows of the flame's texture standing on the wick. */
    private static JsonObject flamePlane(boolean alongZ, int height)
    {
        var element = new JsonObject();
        element.add("from", alongZ ? decimals(8, 1.5, 4) : decimals(4, 1.5, 8));
        element.add("to", alongZ ? decimals(8, 1.5 + height, 12) : decimals(12, 1.5 + height, 8));
        element.addProperty("shade", false);
        element.addProperty("light_emission", RUNE_EMISSION);
        var rotation = new JsonObject();
        rotation.add("origin", vector(8, 8, 8));
        rotation.addProperty("axis", "y");
        rotation.addProperty("angle", 45);
        element.add("rotation", rotation);
        var faces = new JsonObject();
        for (var face : alongZ ? new Direction[] { Direction.EAST, Direction.WEST } : new Direction[] { Direction.NORTH, Direction.SOUTH })
        {
            var json = new JsonObject();
            json.addProperty("texture", "#flame");
            json.add("uv", vector(4, 16 - height, 12, 16));
            faces.add(face.getSerializedName(), json);
        }
        element.add("faces", faces);
        return element;
    }

    /** A pilgrim's blood veil: a sheet of falling black blood a pixel thick across the way in, both its faces flowing. */
    private static void bloodVeil(BlockModelGenerators generator)
    {
        var block = ShoresContent.BLOOD_VEIL;
        var texture = MODID + ":block/shores/blood_veil";
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", texture);
            textures.addProperty("veil", texture);
            var faces = new JsonObject();
            for (var face : new Direction[] { Direction.NORTH, Direction.SOUTH })
            {
                var json = new JsonObject();
                json.addProperty("texture", "#veil");
                json.add("uv", vector(0, 0, 16, 16));
                faces.add(face.getSerializedName(), json);
            }
            var element = new JsonObject();
            element.add("from", decimals(0, 0, 7.5));
            element.add("to", decimals(16, 16, 8.5));
            element.add("faces", faces);
            var elements = new JsonArray();
            elements.add(element);
            var json = new JsonObject();
            json.add("textures", textures);
            json.add("elements", elements);
            return json;
        });
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
        generator.registerSimpleItemModel(block, generator.createFlatItemModel(block.asItem(), texture("blood_veil")));
    }

    /**
     * The Precentor's grille: two upright bars of pale stone a block and two crossbars set back between them, every eight pixels each way so the lattice
     * runs on unbroken from block to block, its stone grained along the bars so any strip of it reads as one.
     */
    private static void precentorGrille(BlockModelGenerators generator)
    {
        var block = ShoresContent.PRECENTOR_GRILLE;
        var texture = MODID + ":block/shores/precentor_grille";
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, () ->
        {
            var textures = new JsonObject();
            textures.addProperty("particle", texture);
            textures.addProperty("bars", texture);
            var elements = new JsonArray();
            for (int[] bar : GRILLE_BARS)
                elements.add(grillePiece(decimals(bar[0], 0, 6), decimals(bar[1], 16, 10), Direction.values()));
            for (int[] cross : GRILLE_CROSSBARS)
                elements.add(grillePiece(decimals(0, cross[0], 6.5), decimals(16, cross[1], 9.5),
                        new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN }));
            var json = new JsonObject();
            json.addProperty("parent", "minecraft:block/block");
            json.add("textures", textures);
            json.add("elements", elements);
            return json;
        });
        generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    private static JsonObject grillePiece(JsonArray from, JsonArray to, Direction[] sides)
    {
        var faces = new JsonObject();
        for (var face : sides)
        {
            var json = new JsonObject();
            json.addProperty("texture", "#bars");
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);
        return element;
    }

    private static JsonArray decimals(double... values)
    {
        var array = new JsonArray();
        for (double value : values)
            array.add(value);
        return array;
    }

    /**
     * A kiln's crucible: a squat box of dark rock under a pale rim, and over its sides and top the glowing slits and embers drawn by
     * {@code .claude/tools/shores_kiln.lua}, lit as the runes are. It looks the same firing or not; its smoke tells the two apart.
     */
    private static void kilnCrucible(BlockModelGenerators generator)
    {
        var block = ShoresContent.KILN_CRUCIBLE;
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, ShoresModels::crucibleModel);
        var dispatch = PropertyDispatch.initial(KilnCrucibleBlock.FIRING)
                .select(false, BlockModelGenerators.plainVariant(model))
                .select(true, BlockModelGenerators.plainVariant(model));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, model);
    }

    private static JsonObject crucibleModel()
    {
        var textures = new JsonObject();
        for (var name : List.of("side", "side_glow", "top", "top_glow", "bottom"))
            textures.addProperty(name, MODID + ":block/shores/kiln_crucible_" + name);
        textures.addProperty("particle", MODID + ":block/shores/kiln_crucible_side");

        var elements = new JsonArray();
        elements.add(crucibleBox(false));
        elements.add(crucibleBox(true));
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** The crucible's box, or its glow laid over the same faces, lit whatever the light round it and leaving out its underside. */
    private static JsonObject crucibleBox(boolean glow)
    {
        var element = new JsonObject();
        element.add("from", vector(1, 0, 1));
        element.add("to", vector(15, 11, 15));
        if (glow)
        {
            element.addProperty("shade", false);
            element.addProperty("light_emission", RUNE_EMISSION);
        }
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            if (glow && face == Direction.DOWN)
                continue;
            var json = new JsonObject();
            String texture = switch (face)
            {
                case UP -> "#top";
                case DOWN -> "#bottom";
                default -> "#side";
            };
            json.addProperty("texture", glow ? texture + "_glow" : texture);
            json.add("uv", face.getAxis().isHorizontal() ? vector(1, 5, 15, 16) : vector(1, 1, 15, 15));
            if (face == Direction.DOWN)
                json.addProperty("cullface", "down");
            faces.add(face.getSerializedName(), json);
        }
        element.add("faces", faces);
        return element;
    }

    /** A film of black blood over the ground, cut to its joinings with the pools beside it: north 1, east 2, south 4, west 8. */
    private static void bloodPool(BlockModelGenerators generator)
    {
        var block = ShoresContent.BLACK_BLOOD_POOL;
        // Spilled blood looks as any other
        var dispatch = PropertyDispatch.initial(BlackBloodPoolBlock.NORTH, BlackBloodPoolBlock.EAST, BlackBloodPoolBlock.SOUTH, BlackBloodPoolBlock.WEST,
                BlackBloodPoolBlock.SPILLED);
        for (int mask = 0; mask < 16; mask++)
        {
            var variants = new ArrayList<Weighted<Variant>>();
            for (int index = 0; index < POOL_WEIGHTS.length; index++)
            {
                var texture = MODID + ":block/shores/black_blood_pool_" + mask + "_" + index;
                var model = ModelLocationUtils.getModelLocation(block, "_" + mask + "_" + index);
                generator.modelOutput.accept(model, () -> poolModel(texture));
                variants.add(new Weighted<>(new Variant(model), POOL_WEIGHTS[index]));
            }
            var multi = new MultiVariant(WeightedList.of(variants));
            dispatch.select((mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0, false, multi);
            dispatch.select((mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0, true, multi);
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, generator.createFlatItemModel(block.asItem(), texture("black_blood_pool_0_0")));
    }

    private static JsonObject poolModel(String texture)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", texture);
        textures.addProperty("pool", texture);

        var up = new JsonObject();
        up.addProperty("texture", "#pool");
        up.add("uv", vector(0, 0, 16, 16));
        var faces = new JsonObject();
        faces.add("up", up);
        var element = new JsonObject();
        var from = new JsonArray();
        from.add(0);
        from.add(POOL_LIFT);
        from.add(0);
        var to = new JsonArray();
        to.add(16);
        to.add(POOL_LIFT);
        to.add(16);
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);

        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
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

    /** Every tile of every frieze, plain ashlar but for the carving on its south face. Its item shows the first tile of the Weeper's. */
    private static void relief(BlockModelGenerators generator)
    {
        var block = ShoresContent.PALE_RELIEF;
        var stone = texture("pale_ashlar_c0_0");
        var dispatch = PropertyDispatch.initial(PaleReliefBlock.PICTURE, PaleReliefBlock.TILE);
        for (int picture = 0; picture < ShoresRelief.PICTURES; picture++)
        {
            for (int tile = 0; tile < ShoresRelief.TILES; tile++)
            {
                var faces = new TextureMapping().put(TextureSlot.PARTICLE, stone).put(TextureSlot.NORTH, stone).put(TextureSlot.EAST, stone)
                        .put(TextureSlot.WEST, stone).put(TextureSlot.UP, stone).put(TextureSlot.DOWN, stone)
                        .put(TextureSlot.SOUTH, texture("relief/" + picture + "_" + tile));
                var model = ModelTemplates.CUBE.createWithSuffix(block, "_" + picture + "_" + tile, faces, generator.modelOutput);
                dispatch.select(picture, tile, BlockModelGenerators.plainVariant(model));
            }
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_" + ShoresPilgrim.WEEPER.ordinal() * 2 + "_" + ShoresRelief.COLUMNS / 2));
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

    /** Drifts of gold coin, a model for each depth and top, the tops turned any of four ways so the heaps never line up. */
    private static void coinDrift(BlockModelGenerators generator)
    {
        var block = ShoresContent.COIN_DRIFT;
        var dispatch = PropertyDispatch.initial(net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock.DEPTH);
        Identifier first = null;
        for (int depth = 1; depth <= net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerDrifts.DEPTHS; depth++)
        {
            int height = net.voxelindustry.voidheart.common.content.shores.pilgrim.CoinDriftBlock.height(depth);
            var variants = new ArrayList<Weighted<Variant>>();
            for (int index = 0; index < DRIFT_WEIGHTS.length; index++)
            {
                var model = ModelLocationUtils.getModelLocation(block, "_" + depth + "_" + index);
                var top = MODID + ":block/shores/coin_drift_" + index;
                generator.modelOutput.accept(model, () -> driftModel(top, height));
                var plain = new Variant(model);
                variants.add(new Weighted<>(plain, DRIFT_WEIGHTS[index]));
                variants.add(new Weighted<>(plain.with(BlockModelGenerators.Y_ROT_90), DRIFT_WEIGHTS[index]));
                variants.add(new Weighted<>(plain.with(BlockModelGenerators.Y_ROT_180), DRIFT_WEIGHTS[index]));
                variants.add(new Weighted<>(plain.with(BlockModelGenerators.Y_ROT_270), DRIFT_WEIGHTS[index]));
                if (first == null)
                    first = model;
            }
            dispatch.select(depth, new MultiVariant(WeightedList.of(variants)));
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, first);
    }

    private static JsonObject driftModel(String top, int height)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", top);
        textures.addProperty("top", top);
        textures.addProperty("side", MODID + ":block/shores/coin_drift_side");

        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            var json = new JsonObject();
            json.addProperty("texture", face.getAxis().isHorizontal() ? "#side" : "#top");
            json.add("uv", face.getAxis().isHorizontal() ? vector(0, 16 - height, 16, 16) : vector(0, 0, 16, 16));
            if (face != Direction.UP)
                json.addProperty("cullface", face.getSerializedName());
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", vector(0, 0, 0));
        element.add("to", vector(16, height, 16));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);

        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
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

    /** Tide-glass panes laid as vanilla's stained panes are, opaque, their broad faces under the starry dark their renderer lays over them. */
    private static void tidePane(BlockModelGenerators generator)
    {
        var pane = ShoresContent.TIDE_GLASS_PANE;
        var mapping = new TextureMapping().put(TextureSlot.PANE, texture("tide_glass_0")).put(TextureSlot.EDGE, texture("tide_glass_pane_top"));
        var post = BlockModelGenerators.plainVariant(ModelTemplates.STAINED_GLASS_PANE_POST.create(pane, mapping, generator.modelOutput));
        var side = BlockModelGenerators.plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE.create(pane, mapping, generator.modelOutput));
        var sideAlt = BlockModelGenerators.plainVariant(ModelTemplates.STAINED_GLASS_PANE_SIDE_ALT.create(pane, mapping, generator.modelOutput));
        var noSide = BlockModelGenerators.plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE.create(pane, mapping, generator.modelOutput));
        var noSideAlt = BlockModelGenerators.plainVariant(ModelTemplates.STAINED_GLASS_PANE_NOSIDE_ALT.create(pane, mapping, generator.modelOutput));
        generator.registerSimpleItemModel(pane.asItem(), generator.createFlatItemModel(pane.asItem()));
        generator.blockStateOutput.accept(MultiPartGenerator.multiPart(pane)
                .with(post)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.NORTH, true), side)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.EAST, true), side.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.SOUTH, true), sideAlt)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.WEST, true), sideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.NORTH, false), noSide)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.EAST, false), noSideAlt)
                .with(BlockModelGenerators.condition().term(BlockStateProperties.SOUTH, false), noSideAlt.with(BlockModelGenerators.Y_ROT_90))
                .with(BlockModelGenerators.condition().term(BlockStateProperties.WEST, false), noSide.with(BlockModelGenerators.Y_ROT_270)));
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
