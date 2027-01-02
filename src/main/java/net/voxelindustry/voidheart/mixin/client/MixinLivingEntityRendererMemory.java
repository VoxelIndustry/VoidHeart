package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.InsightMemory;
import net.voxelindustry.voidheart.client.TunnelVision;
import net.voxelindustry.voidheart.client.abomination.SensedFoes;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.armor.ArmorWings;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.render.KleinStarRender;
import net.voxelindustry.voidheart.client.render.star.LevelStaff;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands each mob's remembered and spectral silhouettes to its render state, since only the entity knows whether it was seen, and whether it holds out
 * a staff with a Klein Star growing on it.
 */
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRendererMemory
{
    @Shadow
    protected EntityModel model;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void voidheart$memory(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo callback)
    {
        // A Wraith Veil tunnel reveals what is near through the same silhouette
        state.setData(InsightMemory.ALPHA, Math.max(InsightMemory.alpha(entity), TunnelVision.silhouette(entity, partialTicks)));
        float sensed = SensedFoes.silhouette(entity);
        boolean unseen = sensed > 0 && SensedFoes.isUnseen(entity);
        state.setData(SensedFoes.KEY, unseen ? 0 : sensed);
        state.setData(SensedFoes.UNSEEN, unseen ? sensed : 0);
        // Whoever grows a Klein Star on a staff holds the staff out
        state.setData(KleinStarRender.RAISED_ARM, KleinStarRender.raisedArm(entity));
        // Whoever holds a Furious Sun Mouth open has it level in both hands
        state.setData(LevelStaff.KEY, LevelStaff.of(entity, partialTicks));
        // What a Void Armor wearer's spectral lens shows of it through walls
        state.setData(ArmorSight.SPECTRAL, ArmorSight.silhouette(entity, partialTicks));
        // The Void Armor a player has on, if any, drawn in place of their body
        if (state instanceof AvatarRenderState)
        {
            state.setData(VoidArmorLook.KEY, entity instanceof Player player ? VoidArmorLook.of(player, partialTicks) : VoidArmorLook.NONE);
            state.setData(ArmorWings.KEY, entity instanceof Player player ? ArmorWings.of(player, partialTicks) : ArmorWings.Wings.NONE);
            // What the frame shows of the Chthonian and Firmament seated under it
            state.setData(net.voxelindustry.voidheart.client.armor.FrameSeams.KEY,
                    entity instanceof Player player ? net.voxelindustry.voidheart.client.armor.FrameSeams.of(player)
                                                    : net.voxelindustry.voidheart.common.content.armor.UnderFrame.NONE);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    @SuppressWarnings("unchecked")
    private void voidheart$sensedUnseen(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo callback)
    {
        // The game skips every layer of an invisible mob, the sensed silhouette's among them, so what eyes alone find is shown here, walls or not
        float sensed = state.getDataOrDefault(SensedFoes.UNSEEN, 0F);
        if (sensed <= 0)
            return;
        collector.order(2).submitModel(model, state, poseStack, VoidHeartRenderTypes.SILHOUETTE_SEEN, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(Math.round(sensed * 255), SensedFoes.COLOR), null, 0);
    }
}
