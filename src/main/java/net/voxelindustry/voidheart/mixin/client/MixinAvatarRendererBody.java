package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.voxelindustry.voidheart.client.body.bearing.SplinterLayer;
import net.voxelindustry.voidheart.client.body.farhand.Wrists;
import net.voxelindustry.voidheart.client.body.shedskin.SeamLayer;
import net.voxelindustry.voidheart.client.body.unfinished.OrganLayer;
import net.voxelindustry.voidheart.client.body.unfinished.OrganLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// What a player's body extensions show: a Far Hand's wrists and what Unfinished Flesh grew, on their own arm in first person too, a Shed Skin's seam and The
// Bearing's splinters
@Mixin(AvatarRenderer.class)
public class MixinAvatarRendererBody
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void voidheart$extended(Avatar avatar, AvatarRenderState state, float partialTicks, CallbackInfo callback)
    {
        state.setData(Wrists.KEY, avatar instanceof Player player ? Wrists.of(player, state.bodyRot, partialTicks) : Wrists.Look.WHOLE);
        state.setData(SeamLayer.KEY, avatar instanceof Player player && SeamLayer.shows(player, partialTicks));
        state.setData(SplinterLayer.KEY, avatar instanceof Player player ? SplinterLayer.of(player, partialTicks) : null);
        state.setData(OrganLayer.KEY, avatar instanceof Player player ? OrganLook.of(player, state.skin.model() == PlayerModelType.SLIM, partialTicks) : null);
        if (avatar instanceof Player player)
            state.xRot = OrganLook.lowered(player, state.xRot, partialTicks);
    }

    @Inject(method = "renderHand", at = @At("TAIL"))
    private void voidheart$ownWrist(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, Identifier skinTexture, ModelPart arm, boolean hasSleeve,
                                    CallbackInfo callback)
    {
        var player = Minecraft.getInstance().player;
        if (player == null)
            return;
        float partialTicks = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var model = ((AvatarRenderer<?>) (Object) this).getModel();
        boolean right = arm == model.rightArm;
        var look = Wrists.of(player, player.getYRot(), partialTicks);
        float age = player.tickCount + partialTicks;
        Wrists.show(model, right, look.severed(), look.arm(right).gone(), hasSleeve, age);
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        var grown = OrganLook.of(player, slim, partialTicks);
        if (!look.severed() && grown == null)
            return;
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        if (look.severed())
            Wrists.dark(poseStack, collector, right, slim, look.arm(right).gone(), age);
        if (grown != null)
            OrganLayer.onOwnArm(poseStack, collector, lightCoords, grown, right);
        poseStack.popPose();
    }
}
