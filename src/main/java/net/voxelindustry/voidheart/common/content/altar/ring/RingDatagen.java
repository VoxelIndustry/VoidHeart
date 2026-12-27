package net.voxelindustry.voidheart.common.content.altar.ring;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Accretion Ring, called through EnergyDatagen. Rerun runDatagen after changing it or {@link RingGeometry}, whose boxes each
 * formed piece's model is written from.
 */
public final class RingDatagen
{
    /** Light the channel gives itself in the model while the ring works, so it shows in the dark. */
    private static final int CHANNEL_EMISSION = 15;

    private RingDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var block = RingContent.ACCRETION_RING;
        var loose = ModelTemplates.CUBE_COLUMN.create(block, TextureMapping.column(texture("accretion_ring_side"), texture("accretion_ring_top")), generators.modelOutput);
        var dispatch = PropertyDispatch.initial(AccretionRingBlock.PIECE, BlockStateProperties.LIT);
        dispatch.select(0, false, plainVariant(loose));
        dispatch.select(0, true, plainVariant(loose));
        for (int piece = 1; piece <= RingLayout.PIECES; piece++)
        {
            for (boolean lit : new boolean[]{ false, true })
            {
                int at = piece;
                var model = ModelLocationUtils.getModelLocation(block, "_" + piece + (lit ? "_lit" : ""));
                generators.modelOutput.accept(model, () -> pieceModel(at, lit));
                dispatch.select(piece, lit, plainVariant(model));
            }
        }
        generators.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
    }

    private static Material texture(String path)
    {
        return new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + path));
    }

    /**
     * No face is culled: a neighbouring piece's shape would cull one its model doesn't cover.
     */
    private static JsonObject pieceModel(int piece, boolean lit)
    {
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/accretion_ring_top");
        textures.addProperty("rim", MODID + ":block/accretion_ring_rim");
        textures.addProperty("body", MODID + ":block/accretion_ring_body");
        textures.addProperty("metal", MODID + ":block/accretion_ring_metal");
        textures.addProperty("channel", MODID + ":block/accretion_ring_channel" + (lit ? "_lit" : ""));

        var elements = new JsonArray();
        for (var box : RingGeometry.piece(piece))
        {
            var element = new JsonObject();
            element.add("from", vector(box.x0(), box.y0(), box.z0()));
            element.add("to", vector(box.x1(), box.y1(), box.z1()));
            if (lit && box.skin() == RingGeometry.Skin.CHANNEL)
                element.addProperty("light_emission", CHANNEL_EMISSION);
            var faces = new JsonObject();
            for (var face : box.faces())
            {
                var json = new JsonObject();
                json.addProperty("texture", "#" + box.skin().key());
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

    private static JsonArray vector(int... values)
    {
        var array = new JsonArray();
        for (var value : values)
            array.add(value);
        return array;
    }

    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(RingContent.ACCRETION_RING);
    }
}
