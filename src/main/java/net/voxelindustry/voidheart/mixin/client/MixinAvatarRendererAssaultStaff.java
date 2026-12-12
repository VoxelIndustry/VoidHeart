package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A wearer with the Assault Staff raised holds nothing in its arm, which the cannon has taken the place of.
 */
@Mixin(AvatarRenderer.class)
public class MixinAvatarRendererAssaultStaff
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void voidheart$emptyCannonHand(net.minecraft.world.entity.Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo callback)
    {
        if (!(entity instanceof Player player) || !AssaultStaff.armed(player))
            return;
        if (state.mainArm == HumanoidArm.RIGHT)
        {
            state.rightHandItemState.clear();
            state.rightHandItemStack = ItemStack.EMPTY;
            state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        }
        else
        {
            state.leftHandItemState.clear();
            state.leftHandItemStack = ItemStack.EMPTY;
            state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        }
    }
}
