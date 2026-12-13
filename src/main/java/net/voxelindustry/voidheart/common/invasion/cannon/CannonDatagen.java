package net.voxelindustry.voidheart.common.invasion.cannon;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.core.Direction;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.data.energy.EnergyRecipes;

import static net.minecraft.client.data.models.BlockModelGenerators.plainVariant;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Datagen hand-off for the Contravoid Cannon, called through EnergyDatagen. Its middle is a block of polished voidstone, bronze-inlaid on top, under the
 * yoke and barrel its renderer draws; its frame a lower course of polished voidstone round it.
 */
public final class CannonDatagen
{
    private CannonDatagen()
    {
    }

    public static void blockModels(BlockModelGenerators generators)
    {
        var side = Identifier.fromNamespaceAndPath(MODID, "block/voidstone_polished");
        var top = Identifier.fromNamespaceAndPath(MODID, "block/bronze_inlaid_voidstone");
        var middle = Identifier.fromNamespaceAndPath(MODID, "block/contravoid_cannon");
        var frame = Identifier.fromNamespaceAndPath(MODID, "block/contravoid_cannon_frame");
        generators.modelOutput.accept(middle, () -> box(side, top, 14));
        generators.modelOutput.accept(frame, () -> box(side, side, 10));
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(CannonContent.CONTRAVOID_CANNON, plainVariant(middle)));
        generators.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(CannonContent.CANNON_FRAME, plainVariant(frame)));
    }

    public static void itemModels(ItemModelGenerators generators)
    {
        generators.itemModelOutput.accept(CannonContent.CONTRAVOID_CANNON.asItem(),
                ItemModelUtils.plainModel(Identifier.fromNamespaceAndPath(MODID, "block/contravoid_cannon")));
    }

    /**
     * Steel and inlaid voidstone round an ampoule of Contravoid, the catalyst no other rite asks.
     */
    public static void recipes(EnergyRecipes recipes)
    {
        recipes.altar("contravoid_cannon", CannonContent.CONTRAVOID_CANNON, VoidHeartItems.CONTRAVOID_AMPOULE,
                VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartItems.SEETHING_STEEL_INGOT, VoidHeartBlocks.BRONZE_INLAID_VOIDSTONE,
                VoidHeartBlocks.BRONZE_INLAID_VOIDSTONE, VoidHeartBlocks.VOIDSTONE_POLISHED, VoidHeartBlocks.VOIDSTONE_POLISHED,
                VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.AZURIUM_SHARD);
    }

    /** Only folding gives it back, but a table stands for the block itself. */
    public static void loot(BlockLootSubProvider loot)
    {
        loot.dropSelf(CannonContent.CONTRAVOID_CANNON);
        loot.add(CannonContent.CANNON_FRAME, BlockLootSubProvider.noDrop());
    }

    private static JsonObject box(Identifier side, Identifier top, float height)
    {
        var faces = new JsonObject();
        for (var face : Direction.values())
        {
            var quad = new JsonObject();
            var uv = new JsonArray();
            float v0 = face.getAxis() == Direction.Axis.Y ? 0 : 16 - height;
            uv.add(0);
            uv.add(v0);
            uv.add(16);
            uv.add(16);
            quad.add("uv", uv);
            quad.addProperty("texture", face == Direction.UP ? "#top" : "#side");
            if (face != Direction.UP)
                quad.addProperty("cullface", face.getSerializedName());
            faces.add(face.getSerializedName(), quad);
        }
        var element = new JsonObject();
        var from = new JsonArray();
        from.add(0);
        from.add(0);
        from.add(0);
        var to = new JsonArray();
        to.add(16);
        to.add(height);
        to.add(16);
        element.add("from", from);
        element.add("to", to);
        element.add("faces", faces);
        var elements = new JsonArray();
        elements.add(element);
        var textures = new JsonObject();
        textures.addProperty("particle", side.toString());
        textures.addProperty("side", side.toString());
        textures.addProperty("top", top.toString());
        var model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }
}
