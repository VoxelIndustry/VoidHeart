package net.voxelindustry.voidheart.client.render.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The channels cut into Chthonian and Firmament armour, drawn over each worn piece wherever armour is drawn: the void held in them and, on Firmament,
 * its power lines. Each layer's channel map lies on the armour's own layout, painted by {@code .claude/tools/chthonian_armour.lua}.
 */
public final class ChthonianChannels
{
    /** After the armour's own layers, its trim and the trim's glint, which vanilla draws from the order it is given up to two past it. */
    private static final int ORDER_PAST_ARMOUR = 3;

    private static final Identifier CHTHONIAN          = channels("chthonian");
    private static final Identifier CHTHONIAN_LEGGINGS = channels("chthonian_leggings");
    private static final Identifier FIRMAMENT          = channels("firmament");
    private static final Identifier FIRMAMENT_LEGGINGS = channels("firmament_leggings");

    private ChthonianChannels()
    {
    }

    private static Identifier channels(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/equipment/channels/" + name + ".png");
    }

    static @Nullable Identifier channels(EquipmentClientInfo.LayerType layer, ResourceKey<EquipmentAsset> asset)
    {
        boolean leggings = layer == EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS;
        if (!leggings && layer != EquipmentClientInfo.LayerType.HUMANOID)
            return null;
        if (ChthonianContent.CHTHONIAN_ASSET.equals(asset))
            return leggings ? CHTHONIAN_LEGGINGS : CHTHONIAN;
        if (ChthonianContent.FIRMAMENT_ASSET.equals(asset))
            return leggings ? FIRMAMENT_LEGGINGS : FIRMAMENT;
        return null;
    }

    public static <S> void submit(EquipmentClientInfo.LayerType layer, ResourceKey<EquipmentAsset> asset, Model<? super S> model, S state,
                                  PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int order)
    {
        var channels = channels(layer, asset);
        if (channels == null)
            return;
        collector.order(order + ORDER_PAST_ARMOUR).submitModel(model, state, poseStack, VoidHeartRenderTypes.armourVoid(channels), lightCoords,
                OverlayTexture.NO_OVERLAY, -1);
    }
}
