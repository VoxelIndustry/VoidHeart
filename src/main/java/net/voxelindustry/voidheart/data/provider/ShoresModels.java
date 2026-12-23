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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.BledAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.CoursedBlock;
import net.voxelindustry.voidheart.common.content.shores.ImpactAshlarBlock;
import net.voxelindustry.voidheart.common.content.shores.MooringChainBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsBowlBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsTableBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.HungCenserBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.BellRopeBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.AvenueLampBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.LampPostBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.LedgerStoneBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyStelaBlock;
import net.voxelindustry.voidheart.common.world.shores.TallyField;
import net.voxelindustry.voidheart.common.world.shores.AvenueLight;
import net.voxelindustry.voidheart.common.world.shores.MessImpact;
import net.voxelindustry.voidheart.common.world.shores.MooringChain;
import net.voxelindustry.voidheart.common.content.shores.PaleNicheBlock;
import net.voxelindustry.voidheart.common.content.shores.PaleReliefBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyStakeBlock;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyCairnBlock;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamBlock;
import net.voxelindustry.voidheart.common.content.shores.army.KilnCrucibleBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueOarBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.WeepingMenhirBlock;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusBlock;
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
        varied(generator, ShoresContent.CITADEL_GLASS, "citadel_glass", 6, 6, 4, 2);
        varied(generator, ShoresContent.TIDE_GLASS, "tide_glass", 6, 6, 4, 2);
        tidePane(generator);
        varied(generator, ShoresContent.ASH_SOIL, "ash_soil", 10, 8, 4, 2);
        varied(generator, ShoresContent.TRODDEN_ASH, "trodden_ash", 10, 8, 4, 2);
        varied(generator, ShoresContent.SHORE_ROCK, "shore_rock", 8, 8, 5, 3);
        paleAshlar(generator);
        mooringChain(generator);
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
        felledMess(generator);
        crackedAshlar(generator);
        fieldCanvas(generator);
        transportHull(generator);
        sarcophagus(generator);
        weepingMenhir(generator);
        varied(generator, ShoresContent.TARN_CRUST, "tarn_crust", 10, 8, 4, 2);
        paleUrn(generator);
        flotsam(generator);
        tollBox(generator);
        survey(generator);
        barqueOar(generator);
        lampPost(generator);
        avenueLamp(generator);
        stelae(generator);
        alms(generator);
        censer(generator);
        bell(generator);
    }

    /** How often each plain look of the Tallyman's stelae comes up, as {@code .claude/tools/shores_marks.lua} draws them. */
    private static final int[] STELA_WEIGHTS = { 10, 6, 3 };

    /**
     * The Tallyman's stelae and ledger stones, one dressed stone. A stela's courses are thin slabs turned the way its face looks: plain ones in random looks,
     * faces cut with their notches, and a blank head under a flat cap. The ledger's are whole blocks: plain courses in random looks, a face carved with a
     * tile of its book, and a head rounded off on its shoulders. The textures come from {@code .claude/tools/shores_marks.lua}.
     */
    private static void stelae(BlockModelGenerators generator)
    {
        var stela = ShoresContent.TALLY_STELA;
        var top = texture("tally_stela_top");
        var side = texture("tally_stela_0");
        var slabs = new ArrayList<Weighted<Variant>>();
        var blocks = new ArrayList<Weighted<Variant>>();
        var ledger = ShoresContent.LEDGER_STONE;
        for (int index = 0; index < STELA_WEIGHTS.length; index++)
        {
            var look = "tally_stela_" + index;
            var slab = ModelLocationUtils.getModelLocation(stela, "_" + index);
            generator.modelOutput.accept(slab, () -> stelaModel(look, false));
            slabs.add(new Weighted<>(new Variant(slab), STELA_WEIGHTS[index]));
            var block = ModelTemplates.CUBE_COLUMN.createWithSuffix(ledger, "_" + index,
                    new TextureMapping().put(TextureSlot.SIDE, texture(look)).put(TextureSlot.END, top), generator.modelOutput);
            blocks.add(new Weighted<>(new Variant(block), STELA_WEIGHTS[index]));
        }
        var plainSlabs = new MultiVariant(WeightedList.of(slabs));
        var plainBlocks = new MultiVariant(WeightedList.of(blocks));
        var notched = new Identifier[TallyField.PER_BLOCK + 1];
        for (int count = 1; count <= TallyField.PER_BLOCK; count++)
        {
            var look = "tally_stela_notches_" + count;
            notched[count] = ModelLocationUtils.getModelLocation(stela, "_notches_" + count);
            generator.modelOutput.accept(notched[count], () -> stelaModel(look, false));
        }
        var head = ModelLocationUtils.getModelLocation(stela, "_head");
        generator.modelOutput.accept(head, () -> stelaModel("tally_stela_0", true));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(stela).with(PropertyDispatch.initial(TallyStelaBlock.FACING, TallyStelaBlock.SHOULDER,
                TallyStelaBlock.NOTCHES).generate((facing, shoulder, count) -> switch (shoulder)
        {
            case LEFT, RIGHT -> turned(head, facing);
            case SQUARE -> count == 0 ? turned(plainSlabs, facing) : turned(notched[count], facing);
        })));
        generator.registerSimpleItemModel(stela, notched[TallyField.PER_BLOCK / 2]);

        var left = ModelLocationUtils.getModelLocation(ledger, "_left");
        var right = ModelLocationUtils.getModelLocation(ledger, "_right");
        generator.modelOutput.accept(left, () -> shoulderModel(LedgerStoneBlock.LEFT_BOXES));
        generator.modelOutput.accept(right, () -> shoulderModel(LedgerStoneBlock.RIGHT_BOXES));
        var book = new Identifier[TallyField.BOOK_TILES];
        for (int tile = 0; tile < TallyField.BOOK_TILES; tile++)
            book[tile] = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(ledger, "_book_" + tile,
                    new TextureMapping().put(TextureSlot.FRONT, texture("ledger_book_" + tile)).put(TextureSlot.SIDE, side).put(TextureSlot.TOP, top),
                    generator.modelOutput);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(ledger).with(PropertyDispatch.initial(LedgerStoneBlock.FACING, LedgerStoneBlock.PART)
                .generate((facing, part) -> switch (part)
                {
                    case LEFT -> turned(left, facing);
                    case RIGHT -> turned(right, facing);
                    case PLAIN, CROWN -> plainBlocks;
                    default -> turned(book[part.ordinal() - LedgerStoneBlock.Part.BOOK_0.ordinal()], facing);
                })));
        generator.registerSimpleItemModel(ledger, book[1]);
    }

    /**
     * A stela's course, a slab across a face turned north as {@link TallyStelaBlock#SLAB_BOXES} lays it: its face in a look, its back and edges in the plain
     * stone and its top cut from the middle of the top. A head's body stops under its cap, which stands a pixel proud of both faces.
     */
    private static JsonObject stelaModel(String look, boolean head)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/tally_stela_0");
        textures.addProperty("face", MODID + ":block/shores/" + look);
        textures.addProperty("stone", MODID + ":block/shores/tally_stela_0");
        textures.addProperty("top", MODID + ":block/shores/tally_stela_top");
        var elements = new JsonArray();
        var body = head ? TallyStelaBlock.HEAD_BOXES[0] : TallyStelaBlock.SLAB_BOXES[0];
        elements.add(stelaBox(body, "#face", !head));
        if (head)
            elements.add(stelaBox(TallyStelaBlock.HEAD_BOXES[1], "#stone", true));
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
    }

    /** One box of a stela, each face's texture taken from where it stands in its block, so a pixel stays a sixteenth of a block. */
    private static JsonObject stelaBox(double[] box, String face, boolean topped)
    {
        var faces = new JsonObject();
        for (var direction : Direction.values())
        {
            if (direction == Direction.UP && !topped)
                continue;
            var json = new JsonObject();
            double[] uv = switch (direction)
            {
                case NORTH, SOUTH -> new double[] { box[0], 16 - box[4], box[3], 16 - box[1] };
                case EAST, WEST -> new double[] { box[2], 16 - box[4], box[5], 16 - box[1] };
                default -> new double[] { box[0], box[2], box[3], box[5] };
            };
            json.add("uv", decimals(uv));
            json.addProperty("texture", switch (direction)
            {
                case NORTH -> face;
                case UP, DOWN -> "#top";
                default -> "#stone";
            });
            if (direction == Direction.DOWN && box[1] == 0)
                json.addProperty("cullface", "down");
            faces.add(direction.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", decimals(box[0], box[1], box[2]));
        element.add("to", decimals(box[3], box[4], box[5]));
        element.add("faces", faces);
        return element;
    }

    /**
     * The Almoner's alms tables and their bowls: a table's thick top over a body set back from both faces, turned the way its front looks, and a stone
     * bowl, heaped with the hall's coin or empty. The textures come from {@code .claude/tools/shores_marks.lua}, the coin from {@code shores_textures.lua}.
     */
    private static void alms(BlockModelGenerators generator)
    {
        var table = ShoresContent.ALMS_TABLE;
        var tableModel = ModelLocationUtils.getModelLocation(table);
        generator.modelOutput.accept(tableModel, () ->
        {
            var elements = new JsonArray();
            elements.add(pieceBox(AlmsTableBlock.BOXES[0], direction -> direction == Direction.UP ? "#top" : direction == Direction.DOWN ? "#stone" : "#side",
                    false));
            elements.add(pieceBox(AlmsTableBlock.BOXES[1], direction -> direction == Direction.UP ? null : direction == Direction.DOWN ? "#stone" : "#side",
                    true));
            return pieceModel(elements, "alms_stone", "stone", "alms_stone", "top", "alms_table_top", "side", "alms_table_side");
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(table).with(PropertyDispatch.initial(AlmsTableBlock.FACING)
                .generate(facing -> turned(tableModel, facing))));
        generator.registerSimpleItemModel(table, tableModel);

        var bowl = ShoresContent.ALMS_BOWL;
        var heaped = ModelLocationUtils.getModelLocation(bowl);
        var empty = ModelLocationUtils.getModelLocation(bowl, "_empty");
        generator.modelOutput.accept(heaped, () -> bowlModel(true));
        generator.modelOutput.accept(empty, () -> bowlModel(false));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(bowl).with(PropertyDispatch.initial(AlmsBowlBlock.HEAPED)
                .select(true, BlockModelGenerators.plainVariant(heaped))
                .select(false, BlockModelGenerators.plainVariant(empty))));
        generator.registerSimpleItemModel(bowl, heaped);
    }

    /** How bright the embers glowing through a censer's piercings are. */
    private static final int CENSER_EMBERS = 13;

    /** The Thurifer's censer: its stone boxes, then its embers laid over the faces they glow through, lit whatever the light round it. */
    private static void censer(BlockModelGenerators generator)
    {
        var block = ShoresContent.HUNG_CENSER;
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, () ->
        {
            var elements = new JsonArray();
            for (double[] box : HungCenserBlock.BOXES)
                elements.add(pieceBox(box, direction -> direction == Direction.UP ? "#top" : direction == Direction.DOWN ? "#bottom" : "#side", false));
            var lid = pieceBox(HungCenserBlock.BOXES[2], direction -> direction == Direction.UP ? "#top_glow" : direction == Direction.DOWN ? null : "#side_glow", false);
            var bowl = pieceBox(HungCenserBlock.BOXES[3], direction -> direction.getAxis().isHorizontal() ? "#side_glow" : null, false);
            for (var glow : List.of(lid, bowl))
            {
                glow.addProperty("shade", false);
                glow.addProperty("light_emission", CENSER_EMBERS);
                elements.add(glow);
            }
            var json = pieceModel(elements, "hung_censer_side", "side", "hung_censer_side", "side_glow", "hung_censer_side_glow", "top", "hung_censer_top",
                    "top_glow", "hung_censer_top_glow", "bottom", "hung_censer_bottom");
            json.addProperty("ambientocclusion", false);
            return json;
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, BlockModelGenerators.plainVariant(model)));
        generator.registerSimpleItemModel(block, model);
    }

    /** A small bell for the great bell's item and particles, its renderer drawing it in the world: lip, sound bow, waist, shoulder, crown, headstock. */
    private static final double[][] BELL_BOXES = { { 1, 0, 1, 15, 2, 15 }, { 2, 2, 2, 14, 5, 14 }, { 3, 5, 3, 13, 10, 13 }, { 4, 10, 4, 12, 12, 12 },
                                                   { 6, 12, 6, 10, 14, 10 }, { 2, 14, 7, 14, 16, 9 } };
    /** The bell's rope, and at its foot the knot and the frayed end under it. */
    private static final double[]   ROPE       = { 7, 0, 7, 9, 16, 9 };
    private static final double[][] ROPE_KNOT  = { { 7, 6, 7, 9, 16, 9 }, { 6, 2, 6, 10, 6, 10 }, { 7, 0, 7, 9, 2, 9 } };

    /** The Precentor's great bell, whose block model only stands for it in hand, and the rope hanging from it, knotted at its foot. */
    private static void bell(BlockModelGenerators generator)
    {
        var bell = ShoresContent.GREAT_BELL;
        var bellModel = ModelLocationUtils.getModelLocation(bell);
        generator.modelOutput.accept(bellModel, () ->
        {
            var elements = new JsonArray();
            for (int index = 0; index < BELL_BOXES.length; index++)
            {
                boolean lip = index == 0;
                elements.add(pieceBox(BELL_BOXES[index], direction -> direction == Direction.DOWN ? lip ? "#mouth" : null : "#bell", false));
            }
            return pieceModel(elements, "great_bell", "bell", "great_bell", "mouth", "great_bell_mouth");
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(bell).with(PropertyDispatch.initial(GreatBellBlock.FACING)
                .generate(facing -> turned(bellModel, facing))));
        generator.registerSimpleItemModel(bell, bellModel);

        var rope = ShoresContent.BELL_ROPE;
        var plain = ModelLocationUtils.getModelLocation(rope);
        var knotted = ModelLocationUtils.getModelLocation(rope, "_knot");
        generator.modelOutput.accept(plain, () ->
        {
            var elements = new JsonArray();
            elements.add(pieceBox(ROPE, direction -> direction.getAxis().isHorizontal() ? "#rope" : null, false));
            return pieceModel(elements, "bell_rope", "rope", "bell_rope");
        });
        generator.modelOutput.accept(knotted, () ->
        {
            var elements = new JsonArray();
            elements.add(pieceBox(ROPE_KNOT[0], direction -> direction.getAxis().isHorizontal() ? "#rope" : null, false));
            elements.add(pieceBox(ROPE_KNOT[1], direction -> "#knot", false));
            elements.add(pieceBox(ROPE_KNOT[2], direction -> direction == Direction.UP ? null : "#knot", false));
            return pieceModel(elements, "bell_rope", "rope", "bell_rope", "knot", "bell_rope_knot");
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(rope).with(PropertyDispatch.initial(BellRopeBlock.KNOT)
                .select(false, BlockModelGenerators.plainVariant(plain))
                .select(true, BlockModelGenerators.plainVariant(knotted))));
        generator.registerSimpleItemModel(rope, knotted);
    }

    /** Its walls, the floor inside them, then the heap filling it to the rim and mounding over it in two steps. */
    private static final double[][] BOWL_WALLS = { { 3, 1, 3, 13, 5, 4 }, { 3, 1, 12, 13, 5, 13 }, { 3, 1, 4, 4, 5, 12 }, { 12, 1, 4, 13, 5, 12 } };
    private static final double[]   BOWL_FLOOR = { 4, 1, 4, 12, 2, 12 };
    private static final double[][] BOWL_HEAP  = { { 4, 2, 4, 12, 5, 12 }, { 5, 5, 5, 11, 6, 11 }, { 6, 6, 6, 10, 7, 10 } };

    private static JsonObject bowlModel(boolean heaped)
    {
        var elements = new JsonArray();
        elements.add(pieceBox(AlmsBowlBlock.FOOT, direction -> "#bowl", true));
        for (double[] wall : BOWL_WALLS)
        {
            // Each wall's face toward the bowl's middle is its inside
            elements.add(pieceBox(wall, direction ->
            {
                double middle = direction.getAxis() == Direction.Axis.X ? (wall[0] + wall[3]) / 2 : (wall[2] + wall[5]) / 2;
                int toward = direction.getAxisDirection().getStep();
                return direction.getAxis().isHorizontal() && (middle - 8) * toward < 0 ? "#inside" : "#bowl";
            }, false));
        }
        elements.add(pieceBox(BOWL_FLOOR, direction -> direction == Direction.UP ? "#inside" : null, false));
        if (heaped)
            for (double[] heap : BOWL_HEAP)
                elements.add(pieceBox(heap, direction -> direction == Direction.UP ? "#coin" : direction == Direction.DOWN ? null : "#coin_side", false));
        return pieceModel(elements, "alms_bowl", "bowl", "alms_bowl", "inside", "alms_bowl_inside", "coin", "coin_drift_0", "coin_side", "coin_drift_side");
    }

    /** A model of boxes from its textures, named in pairs after its particle: each texture's key and its sheet under {@code block/shores}. */
    private static JsonObject pieceModel(JsonArray elements, String particle, String... textures)
    {
        var json = new JsonObject();
        var map = new JsonObject();
        map.addProperty("particle", MODID + ":block/shores/" + particle);
        for (int index = 0; index + 1 < textures.length; index += 2)
            map.addProperty(textures[index], MODID + ":block/shores/" + textures[index + 1]);
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", map);
        json.add("elements", elements);
        return json;
    }

    /** One box, each face's texture taken from where it stands in its block; a face given no texture is left out. */
    private static JsonObject pieceBox(double[] box, java.util.function.Function<Direction, String> texture, boolean cullDown)
    {
        var faces = new JsonObject();
        for (var direction : Direction.values())
        {
            var name = texture.apply(direction);
            if (name == null)
                continue;
            var json = new JsonObject();
            double[] uv = switch (direction)
            {
                case NORTH, SOUTH -> new double[] { box[0], 16 - box[4], box[3], 16 - box[1] };
                case EAST, WEST -> new double[] { box[2], 16 - box[4], box[5], 16 - box[1] };
                default -> new double[] { box[0], box[2], box[3], box[5] };
            };
            json.add("uv", decimals(uv));
            json.addProperty("texture", name);
            if (direction == Direction.DOWN && cullDown && box[1] == 0)
                json.addProperty("cullface", "down");
            faces.add(direction.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", decimals(box[0], box[1], box[2]));
        element.add("to", decimals(box[3], box[4], box[5]));
        element.add("faces", faces);
        return element;
    }

    /** A model facing north turned to a facing, as the oars and menhirs are. */
    private static MultiVariant turned(Identifier model, Direction facing)
    {
        return turned(BlockModelGenerators.plainVariant(model), facing);
    }

    private static MultiVariant turned(MultiVariant variant, Direction facing)
    {
        return switch (facing)
        {
            case EAST -> variant.with(BlockModelGenerators.Y_ROT_90);
            case SOUTH -> variant.with(BlockModelGenerators.Y_ROT_180);
            case WEST -> variant.with(BlockModelGenerators.Y_ROT_270);
            default -> variant;
        };
    }

    /** A head course's stepped shoulder, its tops in the stone's top and every other face in its plain stone, only its foot culled. */
    private static JsonObject shoulderModel(double[][] boxes)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/tally_stela_0");
        textures.addProperty("stone", MODID + ":block/shores/tally_stela_0");
        textures.addProperty("top", MODID + ":block/shores/tally_stela_top");
        var elements = new JsonArray();
        for (double[] box : boxes)
        {
            var faces = new JsonObject();
            for (var face : Direction.values())
            {
                var json = new JsonObject();
                json.addProperty("texture", face == Direction.UP ? "#top" : "#stone");
                if (face == Direction.DOWN && box[1] == 0)
                    json.addProperty("cullface", "down");
                faces.add(face.getSerializedName(), json);
            }
            var element = new JsonObject();
            element.add("from", decimals(box[0], box[1], box[2]));
            element.add("to", decimals(box[3], box[4], box[5]));
            element.add("faces", faces);
            elements.add(element);
        }
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
    }

    /** An avenue's lamp-post: a fluted shaft, its head flaring into a capital. The textures come from {@code .claude/tools/shores_marks.lua}. */
    private static void lampPost(BlockModelGenerators generator)
    {
        var block = ShoresContent.LAMP_POST;
        var shaft = ModelLocationUtils.getModelLocation(block);
        var head = ModelLocationUtils.getModelLocation(block, "_head");
        generator.modelOutput.accept(shaft, () -> postModel(false));
        generator.modelOutput.accept(head, () -> postModel(true));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(LampPostBlock.HEAD)
                .select(false, BlockModelGenerators.plainVariant(shaft))
                .select(true, BlockModelGenerators.plainVariant(head))));
        generator.registerSimpleItemModel(block, head);
    }

    private static JsonObject postModel(boolean head)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/lamp_post");
        textures.addProperty("side", MODID + ":block/shores/lamp_post");
        textures.addProperty("end", MODID + ":block/shores/lamp_post_top");
        var elements = new JsonArray();
        elements.add(postBox(LampPostBlock.SHAFT, !head));
        if (head)
            elements.add(postBox(LampPostBlock.CAPITAL, true));
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** A box of a post, its sides fluted and its ends plain, the shaft's ends drawn only where nothing stands on them. */
    private static JsonObject postBox(double[] box, boolean ends)
    {
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            boolean end = face.getAxis() == Direction.Axis.Y;
            if (end && !ends && face == Direction.UP)
                continue;
            var json = new JsonObject();
            json.addProperty("texture", end ? "#end" : "#side");
            if (end)
                json.addProperty("cullface", face.getSerializedName());
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", decimals(box[0], box[1], box[2]));
        element.add("to", decimals(box[3], box[4], box[5]));
        element.add("faces", faces);
        return element;
    }

    /** The hall's lamps' flame heights an avenue lamp burns at: out, guttering, burning. */
    private static final int[] AVENUE_FLAMES = { 0, 1, 4 };

    /**
     * An avenue's lamp: a cage of pale stone sooted from its roof down, a plate under four posts and a roof with a cap and finial, a wick inside, and lit,
     * the hall's lamps' flame. The cage's texture comes from {@code .claude/tools/shores_marks.lua}.
     */
    private static void avenueLamp(BlockModelGenerators generator)
    {
        var block = ShoresContent.AVENUE_LAMP;
        var dispatch = PropertyDispatch.initial(AvenueLampBlock.FLAME);
        Identifier cold = null;
        for (int flame = AvenueLight.OUT; flame <= AvenueLight.LIT; flame++)
        {
            var model = ModelLocationUtils.getModelLocation(block, "_" + flame);
            int burning = AVENUE_FLAMES[flame];
            generator.modelOutput.accept(model, () -> avenueLampModel(burning));
            dispatch.select(flame, BlockModelGenerators.plainVariant(model));
            if (flame == AvenueLight.OUT)
                cold = model;
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, cold);
    }

    private static JsonObject avenueLampModel(int flame)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/avenue_lamp");
        textures.addProperty("frame", MODID + ":block/shores/avenue_lamp");
        textures.addProperty("wick", MODID + ":block/shores/nave_lamp_wick");
        if (flame > 0)
            textures.addProperty("flame", MODID + ":block/shores/nave_lamp_flame_" + flame);
        var elements = new JsonArray();
        elements.add(lampBox(decimals(3, 0, 3), decimals(13, 2, 13), "#frame"));
        for (int[] corner : new int[][] { { 3, 3 }, { 11, 3 }, { 3, 11 }, { 11, 11 } })
            elements.add(lampBox(decimals(corner[0], 2, corner[1]), decimals(corner[0] + 2, 10, corner[1] + 2), "#frame"));
        elements.add(lampBox(decimals(2.5, 10, 2.5), decimals(13.5, 12, 13.5), "#frame"));
        elements.add(lampBox(decimals(5, 12, 5), decimals(11, 14, 11), "#frame"));
        elements.add(lampBox(decimals(7, 14, 7), decimals(9, 16, 9), "#frame"));
        elements.add(lampBox(decimals(7.5, 2, 7.5), decimals(8.5, 3, 8.5), "#wick"));
        if (flame > 0)
        {
            int height = FLAME_HEIGHTS[flame];
            elements.add(avenueFlame(flamePlane(true, height)));
            elements.add(avenueFlame(flamePlane(false, height)));
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** The hall's flame plane, stood on this lamp's thicker plate. */
    private static JsonObject avenueFlame(JsonObject plane)
    {
        var from = plane.getAsJsonArray("from");
        var to = plane.getAsJsonArray("to");
        from.set(1, new com.google.gson.JsonPrimitive(from.get(1).getAsDouble() + 1));
        to.set(1, new com.google.gson.JsonPrimitive(to.get(1).getAsDouble() + 1));
        return plane;
    }

    /**
     * A Ferryman's barque's stone oars, lying flat on the ash: the loom's rounded shaft and the blade it runs into, each pointing north and turned to
     * the way it points. Their faces are all cut from the one sheet of {@code .claude/tools/shores_marks.lua}, where they stand on the block.
     */
    private static void barqueOar(BlockModelGenerators generator)
    {
        var block = ShoresContent.BARQUE_OAR;
        var loom = ModelLocationUtils.getModelLocation(block, "_loom");
        var blade = ModelLocationUtils.getModelLocation(block, "_blade");
        generator.modelOutput.accept(loom, () -> oarModel(BarqueOarBlock.LOOM_BOXES));
        generator.modelOutput.accept(blade, () -> oarModel(BarqueOarBlock.BLADE_BOXES));
        var dispatch = PropertyDispatch.initial(BarqueOarBlock.FACING, BarqueOarBlock.PART).generate((facing, part) ->
        {
            var model = BlockModelGenerators.plainVariant(part == BarqueOarBlock.Part.BLADE ? blade : loom);
            return switch (facing)
            {
                case EAST -> model.with(BlockModelGenerators.Y_ROT_90);
                case SOUTH -> model.with(BlockModelGenerators.Y_ROT_180);
                case WEST -> model.with(BlockModelGenerators.Y_ROT_270);
                default -> model;
            };
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, blade);
    }

    private static JsonObject oarModel(double[][] boxes)
    {
        var stone = MODID + ":block/shores/barque_oar";
        var textures = new JsonObject();
        textures.addProperty("particle", stone);
        textures.addProperty("stone", stone);
        var elements = new JsonArray();
        for (double[] box : boxes)
        {
            var faces = new JsonObject();
            for (var face : Direction.values())
            {
                var json = new JsonObject();
                json.addProperty("texture", "#stone");
                if (face == Direction.DOWN && box[1] == 0)
                    json.addProperty("cullface", "down");
                faces.add(face.getSerializedName(), json);
            }
            var element = new JsonObject();
            element.add("from", decimals(box[0], box[1], box[2]));
            element.add("to", decimals(box[3], box[4], box[5]));
            element.add("faces", faces);
            elements.add(element);
        }
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
    }

    /** How often each plain look of the Weeper's menhirs comes up, as {@code .claude/tools/shores_marks.lua} draws them. */
    private static final int[] MENHIR_WEIGHTS = { 10, 8, 5, 3 };

    /**
     * The Weeper's menhirs: plain courses in random looks of the rough stone, their tops weathered; a marked course shows its mark, the eyes, the
     * runnels or the stained foot, on the face it was cut on. The textures come from {@code .claude/tools/shores_marks.lua}.
     */
    private static void weepingMenhir(BlockModelGenerators generator)
    {
        var block = ShoresContent.WEEPING_MENHIR;
        var top = texture("weeping_menhir_top");
        var plain = new ArrayList<Weighted<Variant>>();
        Identifier first = null;
        for (int index = 0; index < MENHIR_WEIGHTS.length; index++)
        {
            var model = ModelTemplates.CUBE_COLUMN.createWithSuffix(block, "_" + index,
                    new TextureMapping().put(TextureSlot.SIDE, texture("weeping_menhir_" + index)).put(TextureSlot.END, top), generator.modelOutput);
            if (index == 0)
                first = model;
            plain.add(new Weighted<>(new Variant(model), MENHIR_WEIGHTS[index]));
        }
        var plainVariants = new MultiVariant(WeightedList.of(plain));
        var marked = new java.util.EnumMap<WeepingMenhirBlock.Mark, Identifier>(WeepingMenhirBlock.Mark.class);
        for (var mark : WeepingMenhirBlock.Mark.values())
        {
            if (mark == WeepingMenhirBlock.Mark.PLAIN)
                continue;
            marked.put(mark, ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(block, "_" + mark.getSerializedName(),
                    new TextureMapping().put(TextureSlot.FRONT, texture("weeping_menhir_" + mark.getSerializedName()))
                            .put(TextureSlot.SIDE, texture("weeping_menhir_0")).put(TextureSlot.TOP, top), generator.modelOutput));
        }
        var dispatch = PropertyDispatch.initial(WeepingMenhirBlock.FACING, WeepingMenhirBlock.MARK).generate((facing, mark) ->
        {
            if (mark == WeepingMenhirBlock.Mark.PLAIN)
                return plainVariants;
            var model = BlockModelGenerators.plainVariant(marked.get(mark));
            return switch (facing)
            {
                case EAST -> model.with(BlockModelGenerators.Y_ROT_90);
                case SOUTH -> model.with(BlockModelGenerators.Y_ROT_180);
                case WEST -> model.with(BlockModelGenerators.Y_ROT_270);
                default -> model;
            };
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, first);
    }

    /**
     * The pale urn: a foot, a belly swelling over it, a shoulder, a neck and a lip, every box's sides cut from the one side sheet where they stand on the
     * block, so its bands and runes ring it; shut, a lid with a knob, and open, its mouth dark and the lid stood on its edge against its west side.
     */
    private static void paleUrn(BlockModelGenerators generator)
    {
        var block = ShoresContent.PALE_URN;
        var shut = ModelLocationUtils.getModelLocation(block);
        var open = ModelLocationUtils.getModelLocation(block, "_open");
        generator.modelOutput.accept(shut, () -> urnModel(false));
        generator.modelOutput.accept(open, () -> urnModel(true));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(PaleUrnBlock.OPEN)
                .select(false, BlockModelGenerators.plainVariant(shut))
                .select(true, BlockModelGenerators.plainVariant(open))));
        generator.registerSimpleItemModel(block, shut);
    }

    /**
     * What the tide leaves on the strand, each shape dry and wet, its long side across the facing it was left at: an overworld's plank crate with two
     * ropes round it, a Daedalus case with two steel bands and a handle, and a dungeon's sack netted over its cloth, which is dyed by its theme
     * (tint 0) and tied at the neck. Each sits a pixel sunk in the ash. The textures come from {@code .claude/tools/shores_flotsam.lua}.
     */
    private static void flotsam(BlockModelGenerators generator)
    {
        var block = ShoresContent.FLOTSAM;
        var models = new java.util.EnumMap<FlotsamBlock.Shape, Identifier[]>(FlotsamBlock.Shape.class);
        for (var shape : FlotsamBlock.Shape.values())
        {
            var dry = ModelLocationUtils.getModelLocation(block, "_" + shape.getSerializedName());
            var wet = ModelLocationUtils.getModelLocation(block, "_" + shape.getSerializedName() + "_wet");
            generator.modelOutput.accept(dry, () -> flotsamModel(shape, ""));
            generator.modelOutput.accept(wet, () -> flotsamModel(shape, "_wet"));
            models.put(shape, new Identifier[] { dry, wet });
        }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(FlotsamBlock.SHAPE, FlotsamBlock.FRESH,
                FlotsamBlock.FACING).generate((shape, fresh, facing) -> turned(models.get(shape)[fresh ? 1 : 0], facing))));
        generator.registerSimpleItemModel(block, models.get(FlotsamBlock.Shape.CRATE)[0]);
    }

    /** A border hold's toll box: a stone of the post with the offering box standing out of its face, its face turned to its facing. */
    private static void tollBox(BlockModelGenerators generator)
    {
        var block = ShoresContent.TOLL_BOX;
        var model = ModelLocationUtils.getModelLocation(block);
        generator.modelOutput.accept(model, ShoresModels::tollBoxModel);
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(
                net.voxelindustry.voidheart.common.content.shores.hold.TollBoxBlock.FACING).generate(facing -> turned(model, facing))));
        generator.registerSimpleItemModel(block, model);
    }

    /** How far the offering box stands out of the toll box's face, and its box in pixels. */
    private static final int[] TOLL_BOX_OUT = { 3, 3, -3, 13, 11, 0 };

    /**
     * The survey's cairn and stake, each turned the way its rag streams: the cairn's lower half its pile's first courses, its upper half the last with the
     * rod standing out of the capstone, and the stake a lone rod. The pile takes the stones' sheet by where each face stands in its block, the rods their
     * banded strip and the rags their sheet. The textures come from {@code .claude/tools/shores_survey.lua}.
     */
    private static void survey(BlockModelGenerators generator)
    {
        var cairn = ShoresContent.SURVEY_CAIRN;
        var lower = ModelLocationUtils.getModelLocation(cairn, "_lower");
        var upper = ModelLocationUtils.getModelLocation(cairn, "_upper");
        generator.modelOutput.accept(lower, () -> surveyModel(SurveyCairnBlock.LOWER_BOXES, null, null, 0));
        generator.modelOutput.accept(upper, () -> surveyModel(SurveyCairnBlock.UPPER_BOXES, SurveyCairnBlock.ROD, SurveyCairnBlock.RAG, 4));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(cairn).with(PropertyDispatch.initial(SurveyCairnBlock.FACING, SurveyCairnBlock.HALF)
                .generate((facing, half) -> turned(half == DoubleBlockHalf.LOWER ? lower : upper, facing))));
        generator.registerSimpleFlatItemModel(cairn.asItem());

        var stake = ShoresContent.SURVEY_STAKE;
        var model = ModelLocationUtils.getModelLocation(stake);
        generator.modelOutput.accept(model, () -> surveyModel(new double[0][], SurveyStakeBlock.ROD, SurveyStakeBlock.RAG, 10));
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(stake).with(PropertyDispatch.initial(SurveyStakeBlock.FACING)
                .generate(facing -> turned(model, facing))));
        generator.registerSimpleItemModel(stake, model);
    }

    /**
     * @param ragU where the rag's tile starts across the rods' sheet, its tied edge on the left
     */
    private static JsonObject surveyModel(double[][] stones, double @org.jspecify.annotations.Nullable [] rod, double @org.jspecify.annotations.Nullable [] rag,
                                          int ragU)
    {
        var elements = new JsonArray();
        for (double[] box : stones)
            elements.add(pieceBox(box, direction -> "#stones", true));
        if (rod != null)
        {
            var faces = new JsonObject();
            for (var direction : Direction.values())
            {
                var json = new JsonObject();
                boolean end = direction.getAxis() == Direction.Axis.Y;
                json.add("uv", end ? decimals(2, 0, 4, 2) : decimals(0, 0, 2, 16));
                json.addProperty("texture", "#rod");
                if (direction == Direction.DOWN && rod[1] == 0)
                    json.addProperty("cullface", "down");
                faces.add(direction.getSerializedName(), json);
            }
            var element = new JsonObject();
            element.add("from", decimals(rod[0], rod[1], rod[2]));
            element.add("to", decimals(rod[3], rod[4], rod[5]));
            element.add("faces", faces);
            elements.add(element);
        }
        if (rag != null)
        {
            // A sheet with no thickness, seen from either side: its tied edge against the rod at the south, streaming north
            double length = rag[5] - rag[2];
            double height = rag[4] - rag[1];
            var faces = new JsonObject();
            var east = new JsonObject();
            east.add("uv", decimals(ragU, 0, ragU + length, height));
            east.addProperty("texture", "#rod");
            faces.add("east", east);
            var west = new JsonObject();
            west.add("uv", decimals(ragU + length, 0, ragU, height));
            west.addProperty("texture", "#rod");
            faces.add("west", west);
            var element = new JsonObject();
            element.add("from", decimals(rag[0], rag[1], rag[2]));
            element.add("to", decimals(rag[3], rag[4], rag[5]));
            element.add("faces", faces);
            elements.add(element);
        }
        var model = pieceModel(elements, stones.length > 0 ? "survey_stones" : "survey_rod", "stones", "survey_stones", "rod", "survey_rod");
        model.addProperty("ambientocclusion", false);
        return model;
    }

    private static JsonObject tollBoxModel()
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/toll_box_face");
        textures.addProperty("face", MODID + ":block/shores/toll_box_face");
        textures.addProperty("stone", MODID + ":block/shores/pale_ashlar_c0_0");
        textures.addProperty("box", MODID + ":block/shores/toll_box");

        var elements = new JsonArray();
        var stone = new JsonObject();
        stone.add("from", vector(0, 0, 0));
        stone.add("to", vector(16, 16, 16));
        var stoneFaces = new JsonObject();
        for (var face : Direction.values())
        {
            var json = new JsonObject();
            json.addProperty("texture", face == Direction.NORTH ? "#face" : "#stone");
            json.addProperty("cullface", face.getSerializedName());
            stoneFaces.add(face.getSerializedName(), json);
        }
        stone.add("faces", stoneFaces);
        elements.add(stone);

        // The offering box: its front carved, its top slotted, its sides plain; it stands on nothing, so its foot shows a side's stone
        var out = new JsonObject();
        out.add("from", vector(TOLL_BOX_OUT[0], TOLL_BOX_OUT[1], TOLL_BOX_OUT[2]));
        out.add("to", vector(TOLL_BOX_OUT[3], TOLL_BOX_OUT[4], TOLL_BOX_OUT[5]));
        var outFaces = new JsonObject();
        outFaces.add("north", tollFace(3, 5, 13, 13));
        outFaces.add("up", tollFace(3, 0, 13, 3));
        outFaces.add("down", tollFace(3, 10, 13, 13));
        outFaces.add("east", tollFace(0, 5, 3, 13));
        outFaces.add("west", tollFace(0, 5, 3, 13));
        out.add("faces", outFaces);
        elements.add(out);

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject tollFace(int u0, int v0, int u1, int v1)
    {
        var json = new JsonObject();
        json.addProperty("texture", "#box");
        json.add("uv", vector(u0, v0, u1, v1));
        return json;
    }

    /** A crate's boxes, from and to in pixels: its body, then its two ropes. */
    private static final double[][] CRATE_BOXES  = {
            { 2, -1, 3, 14, 10, 13 },
            { 4.5, -1, 2.8, 5.5, 10.2, 13.2 },
            { 10.5, -1, 2.8, 11.5, 10.2, 13.2 } };
    /** A case's boxes: its body, its two bands and its handle's posts and grip. */
    private static final double[][] CASE_BOXES   = {
            { 1, -1, 4, 15, 7, 12 },
            { 3.5, -1, 3.8, 4.5, 7.2, 12.2 },
            { 11.5, -1, 3.8, 12.5, 7.2, 12.2 },
            { 6, 7, 7.5, 7, 8.5, 8.5 },
            { 9, 7, 7.5, 10, 8.5, 8.5 },
            { 7, 7.5, 7.5, 9, 8.5, 8.5 } };
    /** A sack's boxes: its belly, its shoulders, its neck and the tuft of its tied mouth; then the cord round its neck. */
    private static final double[][] BUNDLE_BOXES = {
            { 3, -1, 3, 13, 6, 13 },
            { 4, 6, 4, 12, 9, 12 },
            { 6, 9, 6, 10, 11, 10 },
            { 6.5, 11, 6.5, 9.5, 12.5, 9.5 },
            { 5.8, 9.4, 5.8, 10.2, 10.4, 10.2 } };
    /** How far the net stands off the sack's cloth, so the two never share a plane, and the glints off whatever they lie on. */
    private static final double     NET_OFF      = 0.15;
    private static final double     GLINT_OFF    = 0.08;
    /** How bright a wet bundle's glints are, whatever the light round it. */
    private static final int        GLINT_LIGHT  = 10;

    private static JsonObject flotsamModel(FlotsamBlock.Shape shape, String wet)
    {
        var textures = new JsonObject();
        var elements = new JsonArray();
        String particle;
        switch (shape)
        {
            case CRATE ->
            {
                particle = "flotsam_crate_side";
                for (var name : List.of("side", "end", "top", "rope"))
                    textures.addProperty(name, MODID + ":block/shores/flotsam_crate_" + name + wet);
                elements.add(flotsamBox(CRATE_BOXES[0], direction -> direction.getAxis() == Direction.Axis.Z ? "#side"
                        : direction.getAxis() == Direction.Axis.X ? "#end" : direction == Direction.UP ? "#top" : null, false));
                for (int rope = 1; rope < CRATE_BOXES.length; rope++)
                    elements.add(flotsamBox(CRATE_BOXES[rope], direction -> direction == Direction.DOWN ? null : "#rope", false));
            }
            case CASE ->
            {
                particle = "flotsam_case_side";
                for (var name : List.of("side", "end", "top", "band"))
                    textures.addProperty(name, MODID + ":block/shores/flotsam_case_" + name + wet);
                elements.add(flotsamBox(CASE_BOXES[0], direction -> direction.getAxis() == Direction.Axis.Z ? "#side"
                        : direction.getAxis() == Direction.Axis.X ? "#end" : direction == Direction.UP ? "#top" : null, false));
                for (int band = 1; band < CASE_BOXES.length; band++)
                    elements.add(flotsamBox(CASE_BOXES[band], direction -> direction == Direction.DOWN ? null : "#band", false));
            }
            default ->
            {
                particle = "flotsam_bundle_cloth";
                textures.addProperty("cloth", MODID + ":block/shores/flotsam_bundle_cloth" + wet);
                textures.addProperty("net", MODID + ":block/shores/flotsam_bundle_net" + wet);
                textures.addProperty("cord", MODID + ":block/shores/flotsam_crate_rope" + wet);
                for (int box = 0; box < 3; box++)
                    elements.add(flotsamBox(BUNDLE_BOXES[box], direction -> direction == Direction.DOWN ? null : "#cloth", true));
                // The tuft of its tied mouth, turned off the sack's square
                var tuft = flotsamBox(BUNDLE_BOXES[3], direction -> direction == Direction.DOWN ? null : "#cloth", true);
                var turn = new JsonObject();
                turn.add("origin", decimals(8, 11, 8));
                turn.addProperty("axis", "y");
                turn.addProperty("angle", 45);
                tuft.add("rotation", turn);
                elements.add(tuft);
                // The net over its belly and shoulders, its own faces only where the cloth under it shows
                for (int box = 0; box < 2; box++)
                {
                    double[] cloth = BUNDLE_BOXES[box];
                    double[] net = { cloth[0] - NET_OFF, cloth[1], cloth[2] - NET_OFF, cloth[3] + NET_OFF, cloth[4] + NET_OFF, cloth[5] + NET_OFF };
                    boolean top = box == 1;
                    elements.add(flotsamBox(net, direction -> direction == Direction.DOWN || direction == Direction.UP && !top ? null : "#net", false));
                }
                elements.add(flotsamBox(BUNDLE_BOXES[4], direction -> direction.getAxis().isVertical() ? null : "#cord", false));
            }
        }
        // Wet, the starlight of the nothing glints on it, lit whatever the light round it
        if (!wet.isEmpty())
        {
            textures.addProperty("glints", MODID + ":block/shores/flotsam_glints");
            double off = shape == FlotsamBlock.Shape.BUNDLE ? NET_OFF + GLINT_OFF : GLINT_OFF;
            double[] body = switch (shape)
            {
                case CRATE -> CRATE_BOXES[0];
                case CASE -> CASE_BOXES[0];
                case BUNDLE -> BUNDLE_BOXES[0];
            };
            double[] over = { body[0] - off, body[1], body[2] - off, body[3] + off, body[4] + off, body[5] + off };
            var glints = flotsamBox(over, direction -> direction == Direction.DOWN || shape == FlotsamBlock.Shape.BUNDLE && direction == Direction.UP ? null
                    : "#glints", false);
            glints.addProperty("shade", false);
            glints.addProperty("light_emission", GLINT_LIGHT);
            elements.add(glints);
        }
        textures.addProperty("particle", MODID + ":block/shores/" + particle + wet);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * A box of flotsam, each side's picture taken from the middle of its sheet's width at the rows its height stands at, the sheet's foot a pixel under
     * the block where the boxes sink, so the salt and soaking at a sheet's foot only show low down; a top's is taken from its sheet's middle.
     */
    private static JsonObject flotsamBox(double[] box, java.util.function.Function<Direction, String> texture, boolean tinted)
    {
        var faces = new JsonObject();
        for (var direction : Direction.values())
        {
            var name = texture.apply(direction);
            if (name == null)
                continue;
            double wide = direction.getAxis() == Direction.Axis.X ? box[5] - box[2] : box[3] - box[0];
            double tall = direction.getAxis().isVertical() ? box[5] - box[2] : box[4] - box[1];
            var json = new JsonObject();
            json.addProperty("texture", name);
            json.add("uv", direction.getAxis().isVertical()
                    ? decimals(8 - wide / 2, 8 - tall / 2, 8 + wide / 2, 8 + tall / 2)
                    : decimals(8 - wide / 2, 15 - box[4], 8 + wide / 2, 15 - box[1]));
            if (tinted)
                json.addProperty("tintindex", 0);
            faces.add(direction.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", decimals(box[0], box[1], box[2]));
        element.add("to", decimals(box[3], box[4], box[5]));
        element.add("faces", faces);
        return element;
    }

    /** The urn's boxes, foot to lip, each its from and to in pixels. */
    private static final int[][] URN_BOXES = {
            { 5, 0, 5, 11, 2, 11 },
            { 4, 2, 4, 12, 4, 12 },
            { 3, 4, 3, 13, 9, 13 },
            { 4, 9, 4, 12, 11, 12 },
            { 5, 11, 5, 11, 13, 11 },
            { 4, 13, 4, 12, 14, 12 } };
    /** How far the open urn's lid leans in against it, in degrees. */
    private static final float URN_LEAN = -22.5F;

    private static JsonObject urnModel(boolean open)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/pale_urn_side");
        textures.addProperty("side", MODID + ":block/shores/pale_urn_side");
        textures.addProperty("top", MODID + ":block/shores/pale_urn_top");
        textures.addProperty("lid", MODID + ":block/shores/pale_urn_lid");
        textures.addProperty("mouth", MODID + ":block/shores/pale_urn_mouth");

        var elements = new JsonArray();
        for (int index = 0; index < URN_BOXES.length; index++)
        {
            int[] box = URN_BOXES[index];
            boolean lip = index == URN_BOXES.length - 1;
            var element = new JsonObject();
            element.add("from", vector(box[0], box[1], box[2]));
            element.add("to", vector(box[3], box[4], box[5]));
            var faces = new JsonObject();
            for (var face : Direction.values())
            {
                var json = new JsonObject();
                json.addProperty("texture", face == Direction.UP ? lip && open ? "#mouth" : "#top" : face == Direction.DOWN ? "#top" : "#side");
                if (face == Direction.DOWN && box[1] == 0)
                    json.addProperty("cullface", "down");
                faces.add(face.getSerializedName(), json);
            }
            element.add("faces", faces);
            elements.add(element);
        }
        if (!open)
        {
            elements.add(urnBox(vector(5, 14, 5), vector(11, 15, 11), "#lid", null));
            elements.add(urnBox(vector(7, 15, 7), vector(9, 16, 9), "#top", null));
        }
        else
        {
            // Stood on its edge west of the belly, its top face turned out, leaning in onto it
            var rotation = new JsonObject();
            rotation.add("origin", decimals(1.5, 0, 8));
            rotation.addProperty("axis", "z");
            rotation.addProperty("angle", URN_LEAN);
            elements.add(urnBox(decimals(0.5, 0, 5), decimals(1.5, 6, 11), "#lid", rotation));
        }

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** A box of the urn in one texture, its west face drawn from the whole of it when it is the lid stood up. */
    private static JsonObject urnBox(JsonArray from, JsonArray to, String texture, JsonObject rotation)
    {
        var element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        if (rotation != null)
            element.add("rotation", rotation);
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            var json = new JsonObject();
            json.addProperty("texture", texture);
            if (rotation != null && face == Direction.WEST)
            {
                json.add("uv", decimals(5, 5, 11, 11));
                json.addProperty("rotation", 90);
            }
            faces.add(face.getSerializedName(), json);
        }
        element.add("faces", faces);
        return element;
    }

    /** The wrecked transport's hull, weighted as {@code .claude/tools/shores_transport.lua} draws its variants. */
    private static void transportHull(BlockModelGenerators generator)
    {
        varied(generator, ShoresContent.TRANSPORT_HULL, "transport_hull", 10, 8, 5, 2);
        varied(generator, ShoresContent.SCORCHED_TRANSPORT_HULL, "scorched_transport_hull", 8, 6, 3);
        var plate = texture("transport_hull_0");
        var faces = new TextureMapping().put(TextureSlot.SIDE, plate).put(TextureSlot.TOP, plate).put(TextureSlot.BOTTOM, plate);
        var stairs = ShoresContent.TRANSPORT_HULL_STAIRS;
        var straight = ModelTemplates.STAIRS_STRAIGHT.create(stairs, faces, generator.modelOutput);
        generator.blockStateOutput.accept(BlockModelGenerators.createStairs(stairs,
                BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_INNER.create(stairs, faces, generator.modelOutput)), BlockModelGenerators.plainVariant(straight),
                BlockModelGenerators.plainVariant(ModelTemplates.STAIRS_OUTER.create(stairs, faces, generator.modelOutput))));
        generator.registerSimpleItemModel(stairs, straight);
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

    /** The automatons felled about the sealed throne draw themselves from one block entity each, so their blocks only need dust and an icon. */
    private static void felledMess(BlockModelGenerators generator)
    {
        for (var block : List.of(ShoresContent.FELLED_MESS, ShoresContent.FELLED_HULK))
        {
            var particles = ModelTemplates.PARTICLE_ONLY.create(block, TextureMapping.particle(texture("felled_mess")), generator.modelOutput);
            generator.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block, BlockModelGenerators.plainVariant(particles)));
            generator.registerSimpleItemModel(block, generator.createFlatItemModel(block.asItem(), texture("felled_mess")));
        }
    }

    /**
     * Every tile of the cracks a hulk broke round itself, turned the way its wall faces. The wall's far face shows the tile mirrored, so the cracks run on
     * across it too. The tiles come from {@code .claude/tools/shores_felled_mess.lua}.
     */
    private static void crackedAshlar(BlockModelGenerators generator)
    {
        var block = ShoresContent.CITADEL_CRACKED_ASHLAR;
        var models = new Identifier[MessImpact.COLUMNS][MessImpact.ROWS];
        for (int column = 0; column < MessImpact.COLUMNS; column++)
            for (int row = 0; row < MessImpact.ROWS; row++)
            {
                var tile = "impact/" + column + "_" + row;
                models[column][row] = ModelLocationUtils.getModelLocation(block, "_" + column + "_" + row);
                generator.modelOutput.accept(models[column][row], () -> tileModel(tile));
            }
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(
                PropertyDispatch.initial(ImpactAshlarBlock.FACING, ImpactAshlarBlock.COLUMN, ImpactAshlarBlock.ROW)
                        .generate((facing, column, row) -> turned(models[column][row], facing))));
        generator.registerSimpleItemModel(block, models[MessImpact.MIDDLE - 2][MessImpact.FOOT_ROW]);
    }

    /** A whole block showing one tile on every side, mirrored on its south one. */
    private static JsonObject tileModel(String tile)
    {
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            var json = new JsonObject();
            json.add("uv", face == Direction.SOUTH ? decimals(16, 0, 0, 16) : decimals(0, 0, 16, 16));
            json.addProperty("texture", "#tile");
            json.addProperty("cullface", face.getSerializedName());
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", decimals(0, 0, 0));
        element.add("to", decimals(16, 16, 16));
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", "#tile");
        textures.addProperty("tile", MODID + ":block/shores/" + tile);
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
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

    /** How many looks each block of a mooring's chain has, and how often each after the first turns up against it. */
    private static final int MOORING_LOOKS  = 3;
    private static final int MOORING_COMMON = 4;

    /**
     * A mooring's chain: each shape a model of its {@link MooringChain#boxes}, in blackened iron crusted with salt, the eyes' plating darker and saltier
     * where it collects, and where two links pass through each other rusted; a few looks of each, weighted, and a rounded corner turned by its facing.
     * The textures come from {@code .claude/tools/shores_moorings.lua}.
     */
    private static void mooringChain(BlockModelGenerators generator)
    {
        var block = ShoresContent.MOORING_CHAIN;
        var looks = new java.util.EnumMap<MooringChain.Shape, MultiVariant>(MooringChain.Shape.class);
        for (var shape : MooringChain.Shape.values())
        {
            var variants = new ArrayList<Weighted<Variant>>();
            for (int look = 0; look < MOORING_LOOKS; look++)
            {
                var model = ModelLocationUtils.getModelLocation(block, "_" + shape.getSerializedName() + (look == 0 ? "" : "_" + look));
                String suffix = look == 0 ? "" : "_" + look;
                generator.modelOutput.accept(model, () -> mooringModel(shape, suffix));
                variants.add(new Weighted<>(new Variant(model), look == 0 ? MOORING_COMMON : 1));
            }
            looks.put(shape, new MultiVariant(WeightedList.of(variants)));
        }
        var dispatch = PropertyDispatch.initial(MooringChainBlock.SHAPE, MooringChainBlock.FACING).generate((shape, facing) -> switch (facing)
        {
            case EAST -> looks.get(shape).with(BlockModelGenerators.Y_ROT_90);
            case SOUTH -> looks.get(shape).with(BlockModelGenerators.Y_ROT_180);
            case WEST -> looks.get(shape).with(BlockModelGenerators.Y_ROT_270);
            default -> looks.get(shape);
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, ModelLocationUtils.getModelLocation(block, "_" + MooringChain.Shape.RIM_LOW.getSerializedName()));
    }

    private static JsonObject mooringModel(MooringChain.Shape shape, String suffix)
    {
        var iron = MODID + ":block/shores/" + (shape.joint() ? "mooring_rust" : "mooring_iron") + suffix;
        var plate = MODID + ":block/shores/mooring_plate" + suffix;
        boolean eye = shape == MooringChain.Shape.EYE_LOW || shape == MooringChain.Shape.EYE_HIGH;
        var textures = new JsonObject();
        textures.addProperty("particle", iron);
        textures.addProperty("iron", iron);
        textures.addProperty("plate", plate);
        var elements = new JsonArray();
        for (var box : MooringChain.boxes(shape))
        {
            var faces = new JsonObject();
            for (var face : Direction.values())
            {
                var json = new JsonObject();
                json.addProperty("texture", eye && face == Direction.UP ? "#plate" : "#iron");
                faces.add(face.getSerializedName(), json);
            }
            var element = new JsonObject();
            element.add("from", decimals(box.x0(), box.y0(), box.z0()));
            element.add("to", decimals(box.x1(), box.y1(), box.z1()));
            element.add("faces", faces);
            elements.add(element);
        }
        var json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("textures", textures);
        json.add("elements", elements);
        return json;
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

    /**
     * A sarcophagus of pale stone, built facing north, its head at the north: each half a hollow box, its floor and walls two pixels thick, under its half of
     * the lid with an effigy carved on it. Once its husk has risen the foot's half of the lid stands on edge against its side, its carving turned out,
     * and the foot lies open; the head's stays where it was. The textures come from {@code .claude/tools/shores_sarcophagus.lua}.
     */
    private static void sarcophagus(BlockModelGenerators generator)
    {
        var block = ShoresContent.PALE_SARCOPHAGUS;
        var head = ModelLocationUtils.getModelLocation(block, "_head");
        var foot = ModelLocationUtils.getModelLocation(block, "_foot");
        var footOpen = ModelLocationUtils.getModelLocation(block, "_foot_open");
        generator.modelOutput.accept(head, () -> sarcophagusModel(true, false));
        generator.modelOutput.accept(foot, () -> sarcophagusModel(false, false));
        generator.modelOutput.accept(footOpen, () -> sarcophagusModel(false, true));
        var dispatch = PropertyDispatch.initial(PaleSarcophagusBlock.FACING, PaleSarcophagusBlock.PART, PaleSarcophagusBlock.OPEN).generate((facing, part, open) ->
        {
            var model = BlockModelGenerators.plainVariant(part == PaleSarcophagusBlock.Part.HEAD ? head : open ? footOpen : foot);
            return switch (facing)
            {
                case EAST -> model.with(BlockModelGenerators.Y_ROT_90);
                case SOUTH -> model.with(BlockModelGenerators.Y_ROT_180);
                case WEST -> model.with(BlockModelGenerators.Y_ROT_270);
                default -> model;
            };
        });
        generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        generator.registerSimpleItemModel(block, head);
    }

    /** How high the box's walls stand, and its lid's top, in pixels. */
    private static final int SARCOPHAGUS_RIM = 10;
    private static final int SARCOPHAGUS_LID = 12;
    /** How far the foot's lid leans in against the box once pushed off, in degrees. */
    private static final float SARCOPHAGUS_LEAN = -22.5F;

    private static JsonObject sarcophagusModel(boolean head, boolean open)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/shores/pale_sarcophagus_side");
        textures.addProperty("side", MODID + ":block/shores/pale_sarcophagus_side");
        textures.addProperty("end", MODID + ":block/shores/pale_sarcophagus_end_" + (head ? "head" : "foot"));
        textures.addProperty("inside", MODID + ":block/shores/pale_sarcophagus_inside");
        textures.addProperty("lid", MODID + ":block/shores/pale_sarcophagus_lid_" + (head ? "head" : "foot"));

        // The open end meets the other half; the closed one is its head or foot
        int z0 = head ? 1 : 0;
        int z1 = head ? 16 : 15;
        var elements = new JsonArray();
        elements.add(stoneBox(vector(1, 0, z0), vector(15, 2, z1), head, false));
        elements.add(stoneBox(vector(1, 2, z0), vector(3, SARCOPHAGUS_RIM, z1), head, false));
        elements.add(stoneBox(vector(13, 2, z0), vector(15, SARCOPHAGUS_RIM, z1), head, false));
        elements.add(head ? stoneBox(vector(3, 2, 1), vector(13, SARCOPHAGUS_RIM, 3), true, true) : stoneBox(vector(3, 2, 13), vector(13, SARCOPHAGUS_RIM, 15), false, true));
        if (!open)
        {
            var lid = new JsonObject();
            lid.add("from", decimals(0.5, SARCOPHAGUS_RIM, head ? 0.5 : 0));
            lid.add("to", decimals(15.5, SARCOPHAGUS_LID, head ? 16 : 15.5));
            var faces = new JsonObject();
            // The foot's lid leaves off the end it lays against the head's; the head's keeps its end, which shows once the foot's is pushed off
            for (var face : Direction.values())
            {
                if (!head && face == Direction.NORTH)
                    continue;
                var json = new JsonObject();
                json.addProperty("texture", face == Direction.UP ? "#lid" : "#side");
                faces.add(face.getSerializedName(), json);
            }
            lid.add("faces", faces);
            elements.add(lid);
        }
        else
            elements.add(leaningLid());

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /**
     * One piece of the box: its outer faces in the box's stone, its end's in the end's carving, those turned into the box in its dark.
     *
     * @param end whether it is the box's head or foot end rather than its floor or a long wall
     */
    private static JsonObject stoneBox(JsonArray from, JsonArray to, boolean head, boolean end)
    {
        int x0 = from.get(0).getAsInt(), x1 = to.get(0).getAsInt();
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            String texture;
            if (face == Direction.DOWN)
                texture = "#side";
            else if (end)
                texture = face == (head ? Direction.NORTH : Direction.SOUTH) ? "#end" : face == Direction.UP ? "#side" : "#inside";
            else if (face == Direction.UP)
                texture = x0 == 1 && x1 == 15 ? "#inside" : "#side";
            else if (face == Direction.WEST)
                texture = x0 == 1 ? "#side" : "#inside";
            else if (face == Direction.EAST)
                texture = x1 == 15 ? "#side" : "#inside";
            else if (face == (head ? Direction.SOUTH : Direction.NORTH))
                continue;
            else
                texture = "#side";
            var json = new JsonObject();
            json.addProperty("texture", texture);
            if (face == Direction.DOWN)
                json.addProperty("cullface", "down");
            faces.add(face.getSerializedName(), json);
        }
        var element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);
        return element;
    }

    /** The foot's half of the lid stood on its long edge against the box's west side, its carving turned out and its top leaning in on the rim. */
    private static JsonObject leaningLid()
    {
        var element = new JsonObject();
        element.add("from", decimals(-5, 0, 0.5));
        element.add("to", decimals(-3, 15, 15.5));
        var rotation = new JsonObject();
        rotation.add("origin", decimals(-3, 0, 8));
        rotation.addProperty("axis", "z");
        rotation.addProperty("angle", SARCOPHAGUS_LEAN);
        element.add("rotation", rotation);
        var faces = new JsonObject();
        faces.add("west", lidFace("#lid", decimals(0.5, 0.5, 15.5, 15.5), 90));
        faces.add("east", lidFace("#side", decimals(0.5, 1, 15.5, 16), 0));
        faces.add("north", lidFace("#side", decimals(0, 1, 2, 16), 0));
        faces.add("south", lidFace("#side", decimals(14, 1, 16, 16), 0));
        faces.add("up", lidFace("#side", decimals(0, 0.5, 2, 15.5), 0));
        faces.add("down", lidFace("#side", decimals(14, 0.5, 16, 15.5), 0));
        element.add("faces", faces);
        return element;
    }

    private static JsonObject lidFace(String texture, JsonArray uv, int rotation)
    {
        var json = new JsonObject();
        json.addProperty("texture", texture);
        json.add("uv", uv);
        if (rotation != 0)
            json.addProperty("rotation", rotation);
        return json;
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
