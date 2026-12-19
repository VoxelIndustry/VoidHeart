package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.voxelindustry.voidheart.client.render.armor.ChthonianChannels;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the channels of Chthonian and Firmament armour over each piece, wherever armour is drawn: on players, armour stands and mobs alike.
 */
@Mixin(EquipmentLayerRenderer.class)
public class MixinEquipmentLayerRendererChthonian
{
    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;"
            + "Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V", at = @At("TAIL"))
    private <S> void voidheart$channels(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> asset, Model<? super S> model, S state,
                                        ItemStack stack, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                        @Nullable Identifier playerTexture, int outlineColor, int order, CallbackInfo ci)
    {
        ChthonianChannels.submit(layerType, asset, model, state, poseStack, collector, lightCoords, order);
    }
}
