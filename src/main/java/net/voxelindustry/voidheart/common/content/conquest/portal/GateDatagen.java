package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Vec3i;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for a conquest portal. Its bricks keep the courses of the wall they came from whichever side of the opening they lie on, so each side has
 * a model of its own rather than one turned about, with an inlay along the edges nearest the opening.
 */
public final class GateDatagen
{
    private static final double OVER = 0.02, OVER_THAT = 0.04;
    private static final int    GLOWS = 15;
    /** The core's socket, from the middle of a face, and how far its ring and its gem stand out of it, in sixteenths. */
    private static final double SOCKET = 5, RING = 1.5, RING_OUT = 0.6, GEM = 2, GEM_OUT = 0.9;
    private static final int    DAY_FROM = 10;

    private GateDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        for (var block : new ConquestFrameBlock[] { GateContent.FRAME, GateContent.CORE })
        {
            for (var inward : Direction.values())
                for (boolean lit : new boolean[] { false, true })
                    generators.modelOutput.accept(model(block, inward, lit), () -> brick(block == GateContent.CORE, inward, lit));
            generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(ConquestFrameBlock.INWARD, ConquestFrameBlock.LIT)
                    .generate((inward, lit) -> plainVariant(model(block, inward, lit)))));
        }
        generators.registerSimpleItemModel(GateContent.CORE, model(GateContent.CORE, Direction.UP, true));
        var veil = GateContent.VEIL;
        for (var along : new Axis[] { Axis.X, Axis.Z })
            for (boolean day : new boolean[] { false, true })
                generators.modelOutput.accept(veil(along, day), () -> sheet(along, day));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(veil).with(PropertyDispatch.initial(ConquestVeilBlock.ALONG, ConquestVeilBlock.LIGHT)
                .generate((along, light) -> plainVariant(veil(along, light >= DAY_FROM)))));
    }

    private static Identifier model(Block block, Direction inward, boolean lit)
    {
        return ModelLocationUtils.getModelLocation(block, "_" + inward.getSerializedName() + (lit ? "_lit" : ""));
    }

    private static Identifier veil(Axis along, boolean day)
    {
        return ModelLocationUtils.getModelLocation(GateContent.VEIL, "_" + along.getSerializedName() + (day ? "_day" : "_night"));
    }

    private static JsonObject brick(boolean core, Direction inward, boolean lit)
    {
        var textures = new JsonObject();
        texture(textures, "particle", core ? "voidstone_polished" : "voidstone_bricks");
        texture(textures, "all", core ? "voidstone_polished" : "voidstone_bricks");
        var elements = new JsonArray();
        elements.add(box(new double[] { 0, 0, 0 }, new double[] { 16, 16, 16 }, "#all", true, Direction.values()));
        texture(textures, "inlay", "conquest/gate_inlay");
        if (lit)
            texture(textures, "vein", "conquest/gate_inlay_lit");
        if (core)
        {
            texture(textures, "metal", "conquest/gate_metal");
            texture(textures, "hollow", "conquest/gate_hollow");
            texture(textures, "gem", lit ? "conquest/gate_gem_lit" : "conquest/gate_gem");
        }
        for (var side : Direction.values())
        {
            if (side.getAxis() == inward.getAxis())
                continue;
            elements.add(laid(side, inward, "#inlay", OVER, false));
            if (lit)
                elements.add(laid(side, inward, "#vein", OVER_THAT, true));
            if (core)
                socket(elements, side, lit);
        }
        return model(textures, elements);
    }

    /** A sheet over the whole of a side, its texture's top toward the opening. */
    private static JsonObject laid(Direction side, Direction inward, String texture, double over, boolean glows)
    {
        double[] low = { 0, 0, 0 }, high = { 16, 16, 16 };
        int axis = side.getAxis().ordinal();
        low[axis] = high[axis] = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 + over : -over;
        var sheet = box(low, high, texture, true, side);
        var face = sheet.getAsJsonObject("faces").getAsJsonObject(side.getSerializedName());
        var uv = new JsonArray();
        for (int corner : new int[] { 0, 0, 16, 16 })
            uv.add(corner);
        face.add("uv", uv);
        face.addProperty("rotation", turned(side, inward));
        if (glows)
            glow(sheet);
        return sheet;
    }

    /** How far a side's texture is turned clockwise for its top to lie toward the opening. */
    private static int turned(Direction side, Direction inward)
    {
        var up = side.getAxis() != Axis.Y ? Direction.UP : side == Direction.UP ? Direction.NORTH : Direction.SOUTH;
        if (inward == up)
            return 0;
        if (inward == up.getOpposite())
            return 180;
        // To the right as the side is looked at
        Vec3i right = up.getUnitVec3i().cross(side.getUnitVec3i());
        return inward.getUnitVec3i().equals(right) ? 90 : 270;
    }

    private static void socket(JsonArray elements, Direction side, boolean lit)
    {
        elements.add(onSide(side, -SOCKET, -SOCKET, SOCKET, SOCKET, OVER_THAT, "#hollow"));
        double in = SOCKET - RING;
        elements.add(onSide(side, -SOCKET, in, SOCKET, SOCKET, RING_OUT, "#metal"));
        elements.add(onSide(side, -SOCKET, -SOCKET, SOCKET, -in, RING_OUT, "#metal"));
        elements.add(onSide(side, -SOCKET, -in, -in, in, RING_OUT, "#metal"));
        elements.add(onSide(side, in, -in, SOCKET, in, RING_OUT, "#metal"));
        var gem = onSide(side, -GEM, -GEM, GEM, GEM, GEM_OUT, "#gem");
        for (var face : gem.getAsJsonObject("faces").entrySet())
        {
            var uv = new JsonArray();
            for (int corner : new int[] { 0, 0, 4, 4 })
                uv.add(corner);
            face.getValue().getAsJsonObject().add("uv", uv);
        }
        if (lit)
            glow(gem);
        elements.add(gem);
    }

    /** A box standing out of a side, told from the side's middle. */
    private static JsonObject onSide(Direction side, double left, double low, double right, double high, double out, String texture)
    {
        double[] from = new double[3], to = new double[3];
        int axis = side.getAxis().ordinal(), across = axis == 0 ? 2 : 0, up = axis == 1 ? 2 : 1;
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        from[axis] = positive ? 16 : -out;
        to[axis] = positive ? 16 + out : 0;
        from[across] = 8 + left;
        to[across] = 8 + right;
        from[up] = 8 + low;
        to[up] = 8 + high;
        var shown = java.util.Arrays.stream(Direction.values()).filter(face -> face != side.getOpposite()).toArray(Direction[]::new);
        return box(from, to, texture, false, shown);
    }

    private static JsonObject sheet(Axis along, boolean day)
    {
        var textures = new JsonObject();
        texture(textures, "particle", "conquest/gate_veil_" + (day ? "day" : "night"));
        var veil = new JsonObject();
        veil.addProperty("sprite", MODID + ":block/conquest/gate_veil_" + (day ? "day" : "night"));
        veil.addProperty("force_translucent", true);
        textures.add("veil", veil);
        double[] low = { 0, 0, 0 }, high = { 16, 16, 16 };
        low[along == Axis.X ? 2 : 0] = 7.5;
        high[along == Axis.X ? 2 : 0] = 8.5;
        var elements = new JsonArray();
        var sheet = along == Axis.X ? box(low, high, "#veil", false, Direction.NORTH, Direction.SOUTH) : box(low, high, "#veil", false, Direction.WEST, Direction.EAST);
        glow(sheet);
        elements.add(sheet);
        var model = model(textures, elements);
        model.addProperty("ambientocclusion", false);
        return model;
    }

    private static JsonObject model(JsonObject textures, JsonArray elements)
    {
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static void texture(JsonObject textures, String name, String path)
    {
        textures.addProperty(name, MODID + ":block/" + path);
    }

    private static JsonObject box(double[] from, double[] to, String texture, boolean culled, Direction... shown)
    {
        var element = new JsonObject();
        element.add("from", vector(from));
        element.add("to", vector(to));
        var faces = new JsonObject();
        for (var side : shown)
        {
            var face = new JsonObject();
            face.addProperty("texture", texture);
            if (culled)
                face.addProperty("cullface", side.getSerializedName());
            faces.add(side.getSerializedName(), face);
        }
        element.add("faces", faces);
        return element;
    }

    private static void glow(JsonObject element)
    {
        element.addProperty("shade", false);
        element.addProperty("light_emission", GLOWS);
    }

    private static JsonArray vector(double[] values)
    {
        var array = new JsonArray();
        for (double value : values)
            array.add(Math.round(value * 100) / 100.0);
        return array;
    }

    /** A brick gives its brick back, and the core the one it was set in as well. */
    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropOther(GateContent.FRAME, VoidHeartBlocks.VOIDSTONE_BRICKS);
        loot.add(GateContent.CORE, block -> LootTable.lootTable().withPool(one(block)).withPool(one(VoidHeartBlocks.VOIDSTONE_BRICKS)));
    }

    private static LootPool.Builder one(ItemLike item)
    {
        return LootPool.lootPool().add(LootItem.lootTableItem(item));
    }
}
