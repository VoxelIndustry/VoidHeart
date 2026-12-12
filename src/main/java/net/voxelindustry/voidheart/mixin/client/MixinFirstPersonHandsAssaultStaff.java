package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.armor.VoidArmorRender;
import net.voxelindustry.voidheart.client.model.armor.VoidArmorModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With the Assault Staff raised, the main hand holds the cannon in first person instead of its rack's weapon, low at the side of the view and aimed along
 * it, its barrels running back as it fires.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class MixinFirstPersonHandsAssaultStaff
{
    /** Where the cannon's shoulder end sits before the eye, in blocks, how far it toes in toward the crosshair and lifts, in degrees, so its barrels show past its breech, and how large it is drawn. */
    @Unique
    private static final float SIDE  = 0.56F;
    @Unique
    private static final float DROP  = -0.33F;
    @Unique
    private static final float AHEAD = -0.32F;
    @Unique
    private static final float TOE   = 17;
    @Unique
    private static final float PITCH = 9;
    @Unique
    private static final float SCALE = 0.7F;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$cannon(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand,
                                  float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                  CallbackInfo callback)
    {
        var player = Minecraft.getInstance().player;
        var model = VoidArmorRender.firstPersonModel();
        if (hand != InteractionHand.MAIN_HAND || player == null || model == null || state.isScoping)
            return;
        var look = VoidArmorLook.of(player, partialTicks);
        if (!look.armed())
            return;

        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int invert = right ? 1 : -1;
        var arm = right ? model.rightArm : model.leftArm;
        var cannon = arm.getChild("cannon");
        poseStack.pushPose();
        poseStack.translate(invert * SIDE, DROP - inverseArmHeight * 0.6F, AHEAD);
        poseStack.rotateDegrees(Axis.YP, invert * TOE);
        poseStack.rotateDegrees(Axis.XP, PITCH);
        // The arm hangs along +y and reaches out along -x; laid along the view, its barrels point ahead and its cell hangs under them
        poseStack.rotateDegrees(Axis.ZP, 180);
        poseStack.rotateDegrees(Axis.XP, -90);
        poseStack.scale(SCALE, SCALE, SCALE);
        arm.resetPose();
        arm.x = invert * 1.2F;
        arm.y = 0;
        arm.z = 0;
        arm.visible = true;
        arm.skipDraw = true;
        arm.getChild("guard").visible = false;
        arm.getChild("piston").visible = false;
        cannon.visible = true;
        cannon.getChild("barrels").y = -look.recoil() * VoidArmorModel.ASSAULT_RECOIL;
        cannon.getChild("cell").y = cannon.getChild("barrels").y * 0.5F;
        cannon.getChild("cell").visible = true;
        // The part is drawn later than it is submitted, so its state stays as set until the frame's next pose resets it
        VoidArmorRender.submitArm(arm, poseStack, collector, lightCoords);
        poseStack.popPose();
        callback.cancel();
    }
}
