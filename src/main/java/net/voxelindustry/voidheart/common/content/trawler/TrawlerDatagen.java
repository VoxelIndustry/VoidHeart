package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.client.renderer.item.EmptyModel;
import net.minecraft.client.renderer.item.RangeSelectItemModel;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngle;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.component.DataComponents;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.client.render.AnchorDepthProperty;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerGeometry.Piece;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Locale;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the World Trawler, called through EnergyDatagen by each provider. Rerun runDatagen after changing it.
 * <p>
 * Each formed piece's model is written from {@link TrawlerGeometry}'s boxes laid out facing north, which also give its shape, and the blockstate turns it.
 */
public final class TrawlerDatagen
{
    /** Light the crown's socket gives its glint in the model, so it shows in the dark. */
    private static final int GLINT_EMISSION = 15;
    /** Turns the anchor's needle is drawn at, clockwise from straight ahead. */
    private static final int NEEDLE_FRAMES = 16;

    private TrawlerDatagen()
    {
    }

    private static Material texture(String path)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + path));
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var pieces = new EnumMap<Piece, Identifier>(Piece.class);
        for (var piece : Piece.values())
        {
            var block = piece == Piece.CROWN ? TrawlerContent.TRAWLER_CROWN : piece.name().startsWith("COLLAR") ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            var model = ModelLocationUtils.getModelLocation(block, "_" + piece.name().toLowerCase(Locale.ROOT));
            generators.modelOutput.accept(model, () -> pieceModel(piece));
            pieces.put(piece, model);
        }

        partBlock(generators, TrawlerContent.TRAWL_COLLAR, "trawl_collar", pieces);
        partBlock(generators, TrawlerContent.TRAWL_RIB, "trawl_rib", pieces);

        var crown = TrawlerContent.TRAWLER_CROWN;
        var loose = ModelTemplates.CUBE_ALL.create(crown, TextureMapping.cube(texture("trawler_crown")), generators.modelOutput);
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(crown).with(PropertyDispatch.initial(TrawlerCrownBlock.FORMED)
                .select(false, plainVariant(loose))
                .select(true, plainVariant(pieces.get(Piece.CROWN)))));
    }

    /** A collar or rib: a plain cube while loose, and its piece turned to its facing once the cage forms. */
    private static void partBlock(BlockModelGenerators generators, Block block, String texture, EnumMap<Piece, Identifier> pieces)
    {
        var loose = ModelTemplates.CUBE_ALL.create(block, TextureMapping.cube(texture(texture)), generators.modelOutput);
        var dispatch = PropertyDispatch.initial(TrawlPartBlock.PART, TrawlPartBlock.FACING);
        for (var part : TrawlPartBlock.Part.values())
        {
            for (var facing : Direction.Plane.HORIZONTAL)
            {
                var piece = part.piece();
                dispatch.select(part, facing, piece == null ? plainVariant(loose) : turned(pieces.get(piece), facing));
            }
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
    }

    private static MultiVariant turned(Identifier model, Direction facing)
    {
        return switch (TrawlerGeometry.turns(facing))
        {
            case 1 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_90);
            case 2 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_180);
            case 3 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_270);
            default -> plainVariant(model);
        };
    }

    /**
     * Every box of a piece with all six faces and the UVs vanilla gives a box from its place in the block, so a pixel stays a sixteenth of a block. No
     * face is culled: the pieces meet inside the cage, where a neighbour's full shape would cull a face its model doesn't cover.
     */
    private static JsonObject pieceModel(Piece piece)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/trawl_cage");
        textures.addProperty("void", MODID + ":block/trawl_cage");
        textures.addProperty("gold", MODID + ":block/cut_ravenous_gold");
        textures.addProperty("glint", MODID + ":block/trawler_glint");

        var elements = new JsonArray();
        for (var box : TrawlerGeometry.canonical(piece))
        {
            var element = new JsonObject();
            element.add("from", vector(box.x0(), box.y0(), box.z0()));
            element.add("to", vector(box.x1(), box.y1(), box.z1()));
            if (box.skin() == TrawlerGeometry.Skin.GLINT)
                element.addProperty("light_emission", GLINT_EMISSION);
            var faces = new JsonObject();
            for (var face : Direction.values())
            {
                var json = new JsonObject();
                json.addProperty("texture", "#" + box.skin().name().toLowerCase(Locale.ROOT));
                // Vanilla takes a box's UVs from its place in the block, which a box in a neighbour's block lies outside of, so give it its place there
                if (!TrawlerGeometry.isOwn(box))
                    json.add("uv", neighbourUv(box, face));
                faces.add(face.getSerializedName(), json);
            }
            element.add("faces", faces);
            elements.add(element);
        }

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** The UVs vanilla would give a box laid in the neighbour's block it lies in, read as if that were its own. */
    private static JsonArray neighbourUv(TrawlerGeometry.Box box, Direction face)
    {
        int sx = Math.floorDiv(box.x0(), 16) * 16, sy = Math.floorDiv(box.y0(), 16) * 16, sz = Math.floorDiv(box.z0(), 16) * 16;
        int x0 = box.x0() - sx, y0 = box.y0() - sy, z0 = box.z0() - sz, x1 = box.x1() - sx, y1 = box.y1() - sy, z1 = box.z1() - sz;
        return switch (face)
        {
            case DOWN -> vector(x0, 16 - z1, x1, 16 - z0);
            case UP -> vector(x0, z0, x1, z1);
            case NORTH -> vector(16 - x1, 16 - y1, 16 - x0, 16 - y0);
            case SOUTH -> vector(x0, 16 - y1, x1, 16 - y0);
            case WEST -> vector(z0, 16 - y1, z1, 16 - y0);
            case EAST -> vector(16 - z1, 16 - y1, 16 - z0, 16 - y0);
        };
    }

    private static JsonArray vector(int... values)
    {
        var array = new JsonArray();
        for (var value : values)
            array.add(value);
        return array;
    }

    /**
     * The anchor lights one more ring for each depth its charge reaches. Inside a bubble its needle, a spark circling it, turns toward the site it
     * must be set at, kept on it as a lodestone target.
     */
    public static void itemModels(ItemModelGenerators generators)
    {
        AnchorDepthProperty.register();
        var anchor = TrawlerContent.TRAWL_ANCHOR;
        var dark = ItemModelUtils.plainModel(generators.createFlatItemModel(anchor, "_0", ModelTemplates.FLAT_ITEM));
        var lit = new ArrayList<RangeSelectItemModel.Entry>();
        for (int depth = 1; depth <= TrawlBalance.MAX_DEPTH; depth++)
            lit.add(ItemModelUtils.override(ItemModelUtils.plainModel(generators.createFlatItemModel(anchor, "_" + depth, ModelTemplates.FLAT_ITEM)), depth));

        var turns = new ArrayList<RangeSelectItemModel.Entry>();
        var ahead = ItemModelUtils.plainModel(generators.createFlatItemModel(anchor, "_needle_00", ModelTemplates.FLAT_ITEM));
        turns.add(ItemModelUtils.override(ahead, 0));
        for (int frame = 1; frame < NEEDLE_FRAMES; frame++)
            turns.add(ItemModelUtils.override(ItemModelUtils.plainModel(generators.createFlatItemModel(anchor, String.format(Locale.ROOT, "_needle_%02d", frame),
                    ModelTemplates.FLAT_ITEM)), frame - 0.5F));
        turns.add(ItemModelUtils.override(ahead, NEEDLE_FRAMES - 0.5F));
        var needle = ItemModelUtils.conditional(ItemModelUtils.hasComponent(DataComponents.LODESTONE_TRACKER),
                ItemModelUtils.rangeSelect(new CompassAngle(true, CompassAngleState.CompassTarget.LODESTONE), NEEDLE_FRAMES, turns),
                new EmptyModel.Unbaked());

        generators.itemModelOutput.accept(anchor, ItemModelUtils.composite(ItemModelUtils.rangeSelect(new AnchorDepthProperty(), dark, lit), needle));

        generators.generateFlatItem(TrawlerContent.WORLD_THREAD, ModelTemplates.FLAT_ITEM);
        generators.generateFlatItem(TrawlerContent.WORLD_KERNEL, ModelTemplates.FLAT_ITEM);
    }

    /**
     * Collars and ribs are cut from polished voidstone around a Ravenous Gold ingot, four at a time. The crown is raised at the altar around a heart of
     * the sea, the one thing a trawler is named for.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        var provider = recipes.provider();
        var output = recipes.output();
        var voidstone = VoidHeartBlocks.VOIDSTONE_POLISHED;
        var gold = VoidHeartItems.RAVENOUS_GOLD_INGOT;

        provider.shaped(RecipeCategory.MISC, TrawlerContent.TRAWL_COLLAR, 4)
                .pattern("VVV").pattern("VGV")
                .define('V', voidstone)
                .define('G', gold)
                .unlockedBy(provider.getHasName(gold), provider.has(gold))
                .save(output);

        provider.shaped(RecipeCategory.MISC, TrawlerContent.TRAWL_RIB, 4)
                .pattern("V  ").pattern("VG ").pattern(" VV")
                .define('V', voidstone)
                .define('G', gold)
                .unlockedBy(provider.getHasName(gold), provider.has(gold))
                .save(output);

        recipes.altar("trawler_crown", TrawlerContent.TRAWLER_CROWN, Items.HEART_OF_THE_SEA,
                VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartBlocks.RAVENOUS_GOLD_BLOCK, VoidHeartItems.VOID_PEARL, VoidHeartItems.VOID_PEARL,
                voidstone, voidstone, Items.IRON_CHAIN, Items.IRON_CHAIN);
    }

    public static void loot(BlockLootSubProvider loot)
    {
        // What lies in the crown drops from its tile, the table stands for the block itself
        loot.dropSelf(TrawlerContent.TRAWL_COLLAR);
        loot.dropSelf(TrawlerContent.TRAWL_RIB);
        loot.dropSelf(TrawlerContent.TRAWLER_CROWN);
    }
}
