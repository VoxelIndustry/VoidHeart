package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryDatagen;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Datagen hand-off for a perch, from {@link PerchGeometry}, and a waymark, whose arrow has a top for each sixteenth of a quarter turn. */
public final class MusterDatagen
{
    private static final double PERCH_SCALE = 0.5;
    private static final int    TOPS = 4, FROM = 2, TO = 14, GLINT = 15;
    private static final double OVER = 0.02;

    private MusterDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var perch = MusterContent.PERCH;
        var lower = ModelLocationUtils.getModelLocation(perch, "_lower");
        var upper = ModelLocationUtils.getModelLocation(perch, "_upper");
        generators.modelOutput.accept(ModelLocationUtils.getModelLocation(perch), () -> FactoryDatagen.item(PerchGeometry.whole(), PERCH_SCALE, 16));
        generators.modelOutput.accept(lower, () -> FactoryDatagen.model(PerchGeometry.half(false), 1, 0));
        generators.modelOutput.accept(upper, () -> FactoryDatagen.model(PerchGeometry.half(true), 1, 0));
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(perch).with(PropertyDispatch.initial(PerchBlock.HALF, PerchBlock.FRONT)
                .generate((half, front) -> FactoryDatagen.turned(half == DoubleBlockHalf.LOWER ? lower : upper, StationGeometry.turns(front)))));

        var mark = MusterContent.WAYMARK;
        generators.modelOutput.accept(ModelLocationUtils.getModelLocation(mark), () -> plate(0, true));
        for (int top = 0; top < TOPS; top++)
        {
            int turned = top;
            generators.modelOutput.accept(ModelLocationUtils.getModelLocation(mark, "_" + top), () -> plate(turned, false));
            generators.modelOutput.accept(ModelLocationUtils.getModelLocation(mark, "_" + top + "_lit"), () -> plate(turned, true));
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(mark).with(PropertyDispatch.initial(WaymarkBlock.POINTS, WaymarkBlock.LIT)
                .generate((points, lit) -> FactoryDatagen.turned(ModelLocationUtils.getModelLocation(mark, "_" + points % TOPS + (lit ? "_lit" : "")), points / TOPS))));
    }

    private static JsonObject plate(int top, boolean lit)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/voidstone_polished");
        textures.addProperty("side", MODID + ":block/voidstone_polished");
        textures.addProperty("top", MODID + ":block/conquest/waymark_" + top);
        var elements = new JsonArray();
        var plate = element(0, 1);
        var faces = new JsonObject();
        for (var side : Direction.values())
            faces.add(side.getSerializedName(), face(side == Direction.UP ? "#top" : "#side", side == Direction.DOWN));
        plate.add("faces", faces);
        elements.add(plate);
        if (lit)
        {
            textures.addProperty("glint", MODID + ":block/conquest/waymark_glint_" + top);
            var glint = element(1 + OVER, 1 + OVER);
            var shown = new JsonObject();
            shown.add("up", face("#glint", false));
            glint.add("faces", shown);
            glint.addProperty("shade", false);
            glint.addProperty("light_emission", GLINT);
            elements.add(glint);
        }
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject element(double low, double high)
    {
        var element = new JsonObject();
        element.add("from", FactoryDatagen.vector(FROM, low, FROM));
        element.add("to", FactoryDatagen.vector(TO, high, TO));
        return element;
    }

    private static JsonObject face(String texture, boolean culled)
    {
        var face = new JsonObject();
        face.addProperty("texture", texture);
        if (culled)
            face.addProperty("cullface", "down");
        return face;
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.add(MusterContent.PERCH, block -> loot.createSinglePropConditionTable(block, PerchBlock.HALF, DoubleBlockHalf.LOWER));
        loot.dropSelf(MusterContent.WAYMARK);
    }
}
