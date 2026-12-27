package net.voxelindustry.voidheart.common.content.hoard.shelf;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;

import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Hoard Shelf's four looks, by {@link CovenantLook}: a back, two posts and two boards, open at the top so that shelves set one over the other read as
 * one. The boards' edge carries the glint, and once widened the back carries the sigil between the upper places, glowing while it is connected.
 */
public final class ShelfModels
{
    private static final int FRONT = 16 - ShelfLayout.DEPTH;
    private static final int BACK  = 16 - ShelfLayout.WOOD;
    private static final int GLOW_LIGHT = 15;

    private ShelfModels()
    {
    }

    public static void generate(BlockModelGenerators generators)
    {
        var plain = ModelLocationUtils.getModelLocation(HoardContent.HOARD_SHELF);
        var dim = plain.withSuffix("_dim");
        var covenant = plain.withSuffix("_covenant");
        var covenantLit = plain.withSuffix("_covenant_lit");
        generators.modelOutput.accept(plain, () -> model("", "", false));
        generators.modelOutput.accept(dim, () -> model("", "_dim", false));
        generators.modelOutput.accept(covenant, () -> model("_covenant", "_dim", false));
        generators.modelOutput.accept(covenantLit, () -> model("_covenant_lit", "", true));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(HoardContent.HOARD_SHELF)
                .with(PropertyDispatch.initial(CovenantLook.COVENANT, CovenantLook.LIT)
                        .select(false, false, plainVariant(dim))
                        .select(false, true, plainVariant(plain))
                        .select(true, false, plainVariant(covenant))
                        .select(true, true, plainVariant(covenantLit)))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    private static JsonObject model(String back, String edge, boolean glows)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/voidstone_polished");
        textures.addProperty("wood", MODID + ":block/voidstone_polished");
        textures.addProperty("back", MODID + ":block/hoard_shelf_back" + back);
        textures.addProperty("edge", MODID + ":block/hoard_shelf_edge" + edge);

        var elements = new JsonArray();
        // The back, whose front is seen between the posts and over the boards
        var backing = box(0, 0, BACK, 16, 16, 16);
        face(backing, Direction.NORTH, "back", null);
        face(backing, Direction.SOUTH, "wood", Direction.SOUTH);
        for (var side : List.of(Direction.UP, Direction.DOWN))
            face(backing, side, "wood", null);
        face(backing, Direction.EAST, "wood", Direction.EAST);
        face(backing, Direction.WEST, "wood", Direction.WEST);
        elements.add(backing);

        for (int x : new int[] { 0, 16 - ShelfLayout.WOOD })
        {
            var post = box(x, 0, FRONT, x + ShelfLayout.WOOD, 16, BACK);
            face(post, Direction.NORTH, "edge", null);
            face(post, Direction.EAST, "wood", x == 0 ? null : Direction.EAST);
            face(post, Direction.WEST, "wood", x == 0 ? Direction.WEST : null);
            face(post, Direction.UP, "wood", null);
            face(post, Direction.DOWN, "wood", null);
            elements.add(post);
        }
        for (int top : new int[] { ShelfLayout.LOWER, ShelfLayout.UPPER })
        {
            var board = box(ShelfLayout.WOOD, top - ShelfLayout.WOOD, FRONT, 16 - ShelfLayout.WOOD, top, BACK);
            face(board, Direction.NORTH, "edge", null);
            face(board, Direction.UP, "wood", null);
            face(board, Direction.DOWN, "wood", null);
            elements.add(board);
        }
        if (glows)
        {
            // The sigil again at full light, on the back's own plane as on the other hoard blocks
            textures.addProperty("glow", MODID + ":block/hoard_shelf_back_covenant_glow");
            var glow = box(0, 0, BACK, 16, 16, 16);
            face(glow, Direction.NORTH, "glow", null);
            glow.addProperty("shade", false);
            glow.addProperty("light_emission", GLOW_LIGHT);
            elements.add(glow);
        }

        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject box(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        var box = new JsonObject();
        box.add("from", vector(x0, y0, z0));
        box.add("to", vector(x1, y1, z1));
        box.add("faces", new JsonObject());
        return box;
    }

    private static void face(JsonObject box, Direction side, String texture, Direction hiddenBy)
    {
        var face = new JsonObject();
        face.addProperty("texture", "#" + texture);
        if (hiddenBy != null)
            face.addProperty("cullface", hiddenBy.getSerializedName());
        box.getAsJsonObject("faces").add(side.getSerializedName(), face);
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
