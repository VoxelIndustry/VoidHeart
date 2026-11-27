package net.voxelindustry.voidheart.data.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPropBox;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Writes each atelier prop's models from its boxes: one model per block it spans, turned to its four facings. A prop in one block gets an item
 * showing the same model; the blocks of a larger prop have none.
 */
final class AtelierPropModels
{
    private static final Map<Character, String> SIDES = Map.of('n', "north", 's', "south", 'e', "east", 'w', "west", 'u', "up", 'd', "down");
    private static final Identifier EMPTY = Identifier.fromNamespaceAndPath(MODID, "block/atelier_prop_empty");

    private AtelierPropModels()
    {
    }

    static void generate(BlockModelGenerators generator)
    {
        generator.modelOutput.accept(EMPTY, () ->
        {
            var model = new JsonObject();
            var textures = new JsonObject();
            textures.addProperty("particle", MODID + ":block/" + AtelierProp.texturePath("brass"));
            model.add("textures", textures);
            return model;
        });
        for (var prop : AtelierProp.values())
        {
            var block = (AtelierPropBlock) AtelierContent.prop(prop);
            var base = ModelLocationUtils.getModelLocation(block);
            if (prop.isSingle())
            {
                var piece = prop.pieces().getFirst();
                generator.modelOutput.accept(base, () -> model(piece.boxes()));
                generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block, plainVariant(base)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
                generator.registerSimpleItemModel(block, base);
                continue;
            }
            var dispatch = PropertyDispatch.initial(AtelierPropBlock.FACING, block.pieceProperty());
            for (int index = 0; index < prop.pieceCount(); index++)
            {
                var piece = prop.piece(index);
                var location = piece == null ? EMPTY : base.withSuffix("_" + index);
                if (piece != null)
                    generator.modelOutput.accept(location, () -> model(piece.boxes()));
                dispatch.select(Direction.NORTH, index, plainVariant(location));
                dispatch.select(Direction.EAST, index, plainVariant(location).with(BlockModelGenerators.Y_ROT_90));
                dispatch.select(Direction.SOUTH, index, plainVariant(location).with(BlockModelGenerators.Y_ROT_180));
                dispatch.select(Direction.WEST, index, plainVariant(location).with(BlockModelGenerators.Y_ROT_270));
            }
            generator.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(dispatch));
        }
    }

    /** Faces without a corner of their own get none written, which draws the texture where the box stands in the block. */
    private static JsonObject model(List<UnderwayPropBox> boxes)
    {
        var used = new TreeSet<String>();
        var elements = new JsonArray();
        for (var box : boxes)
        {
            used.add(box.texture());
            var faces = new JsonObject();
            for (var side : SIDES.values())
                faces.add(side, face(box.texture()));
            for (var face : box.faces())
            {
                used.add(face.texture());
                var json = face(face.texture());
                var uv = new JsonArray();
                uv.add(face.u());
                uv.add(face.v());
                uv.add(face.u() + box.faceWidth(face.side()));
                uv.add(face.v() + box.faceHeight(face.side()));
                json.add("uv", uv);
                faces.add(SIDES.get(face.side()), json);
            }
            var element = new JsonObject();
            element.add("from", vector(box.x0(), box.y0(), box.z0()));
            element.add("to", vector(box.x1(), box.y1(), box.z1()));
            element.add("faces", faces);
            elements.add(element);
        }
        var textures = new JsonObject();
        textures.addProperty("particle", MODID + ":block/" + AtelierProp.texturePath(boxes.getFirst().texture()));
        for (var name : used)
            textures.addProperty(name, MODID + ":block/" + AtelierProp.texturePath(name));
        var model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject face(String texture)
    {
        var face = new JsonObject();
        face.addProperty("texture", "#" + texture);
        return face;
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
