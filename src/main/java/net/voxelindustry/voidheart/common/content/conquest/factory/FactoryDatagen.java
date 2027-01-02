package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry.Piece;

import java.util.HashMap;
import java.util.List;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for a line's rail and stations, called through EnergyDatagen by each provider. Rerun runDatagen after changing it or
 * {@link StationGeometry}, whose boxes each model is written from with its front to the south; the blockstate turns it.
 */
public final class FactoryDatagen
{
    /** A station's item is its blocks shrunk to one, the kiln's more for its height. */
    private static final double ITEM_SCALE = 0.25, KILN_SCALE = 0.17;
    /** How much of a slot one fills, seen from over a corner of its front. */
    private static final double SLOT = 15.5, FROM_OVER = 30, FROM_CORNER = 45;

    private FactoryDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var straight = ModelLocationUtils.getModelLocation(FactoryContent.HOOK_RAIL);
        var corner = ModelLocationUtils.getModelLocation(FactoryContent.HOOK_RAIL, "_corner");
        generators.modelOutput.accept(straight, () -> model(StationGeometry.straight(), 1, 0));
        generators.modelOutput.accept(corner, () -> model(StationGeometry.corner(), 1, 0));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(FactoryContent.HOOK_RAIL).with(PropertyDispatch.initial(HookRailBlock.RUN)
                .generate(run -> turned(run.isStraight() ? straight : corner, HookRailBlock.turns(run)))));

        station(generators, FactoryContent.SCORE_DRUM);
        station(generators, FactoryContent.FRAME_PRESS);
        station(generators, FactoryContent.BLOOD_VAT);
        station(generators, FactoryContent.GRAFTING_ARMS);
        station(generators, FactoryContent.ARMOURY);
        station(generators, FactoryContent.QUICKENING_KILN);
    }

    /** A model for each part of a station, those alike sharing one, and one of all of it for its item. */
    private static void station(BlockModelGenerators generators, StationBlock block)
    {
        double scale = block.station() == Station.KILN ? KILN_SCALE : ITEM_SCALE;
        generators.modelOutput.accept(ModelLocationUtils.getModelLocation(block), () -> item(StationGeometry.whole(block.station()), scale, StationGeometry.SIDE * 16));
        var models = new HashMap<List<Piece>, Identifier>();
        for (int part = 0; part < StationGeometry.parts(block.station()); part++)
        {
            var pieces = StationGeometry.piece(block.station(), part);
            if (models.containsKey(pieces))
                continue;
            var model = ModelLocationUtils.getModelLocation(block, "_" + part);
            models.put(pieces, model);
            generators.modelOutput.accept(model, () -> model(pieces, 1, 0));
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(block.partProperty(), StationBlock.FRONT)
                .generate((Integer part, Direction front) -> turned(models.get(StationGeometry.piece(block.station(), part)), StationGeometry.turns(front)))));
    }

    public static MultiVariant turned(Identifier model, int turns)
    {
        return switch (turns)
        {
            case 1 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_90);
            case 2 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_180);
            case 3 -> plainVariant(model).with(BlockModelGenerators.Y_ROT_270);
            default -> plainVariant(model);
        };
    }

    /** @param wide how many pixels it is square on the floor */
    public static JsonObject item(List<Piece> pieces, double scale, int wide)
    {
        double tall = scale * pieces.stream().mapToInt(piece -> piece.box().y1()).max().orElse(16);
        double across = wide * scale * Math.sqrt(2), upright = Math.cos(Math.toRadians(FROM_OVER)), lying = Math.sin(Math.toRadians(FROM_OVER));
        double grown = SLOT / Math.max(across, tall * upright + across * lying);
        var gui = new JsonObject();
        gui.add("rotation", vector(FROM_OVER, FROM_CORNER, 0));
        gui.add("translation", vector(0, hundredths((8 - tall / 2) * upright * grown), 0));
        gui.add("scale", vector(hundredths(grown), hundredths(grown), hundredths(grown)));
        var display = new JsonObject();
        display.add("gui", gui);
        var model = model(pieces, scale, 8 - wide / 2.0 * scale);
        model.add("display", display);
        return model;
    }

    private static double hundredths(double value)
    {
        return Math.round(value * 100) / 100D;
    }

    /** No face is culled: the parts meet inside a station, where a neighbour's shape would cull a face its model doesn't cover. */
    public static JsonObject model(List<Piece> pieces, double scale, double aside)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/" + StationGeometry.Skin.POLISHED.texture());
        var elements = new JsonArray();
        for (var piece : pieces)
        {
            var box = piece.box();
            textures.addProperty(piece.skin().name().toLowerCase(java.util.Locale.ROOT), MODID + ":block/" + piece.skin().texture());
            var element = new JsonObject();
            element.add("from", vector(box.x0() * scale + aside, box.y0() * scale, box.z0() * scale + aside));
            element.add("to", vector(box.x1() * scale + aside, box.y1() * scale, box.z1() * scale + aside));
            var faces = new JsonObject();
            for (var side : box.faces())
            {
                var face = new JsonObject();
                face.addProperty("texture", "#" + piece.skin().name().toLowerCase(java.util.Locale.ROOT));
                if (scale != 1)
                    face.add("uv", vector(0, 0, across(box.x1() - box.x0(), box.z1() - box.z0(), side), side.getAxis().isVertical()
                            ? Math.min(16, box.z1() - box.z0()) : Math.min(16, box.y1() - box.y0())));
                faces.add(side.getSerializedName(), face);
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

    private static int across(int wide, int deep, Direction side)
    {
        return Math.min(16, side.getAxis() == Direction.Axis.X ? deep : wide);
    }

    public static JsonArray vector(double... values)
    {
        var array = new JsonArray();
        for (var value : values)
            if (value == Math.rint(value))
                array.add((int) value);
            else
                array.add(value);
        return array;
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(FactoryContent.HOOK_RAIL);
        loot.dropSelf(FactoryContent.SCORE_DRUM);
        loot.dropSelf(FactoryContent.FRAME_PRESS);
        loot.dropSelf(FactoryContent.BLOOD_VAT);
        loot.dropSelf(FactoryContent.GRAFTING_ARMS);
        loot.dropSelf(FactoryContent.ARMOURY);
        loot.dropSelf(FactoryContent.QUICKENING_KILN);
    }
}
