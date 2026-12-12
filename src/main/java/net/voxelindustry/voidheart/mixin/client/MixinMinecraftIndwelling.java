package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.voxelindustry.voidheart.client.abomination.IndwellingClient;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingPayloads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While its player looks out of a creature, the attack key bites through it and the use key takes the selected slot's action, and neither reaches the
 * world from the player's own hands.
 */
@Mixin(Minecraft.class)
public class MixinMinecraftIndwelling
{
    @Shadow
    private int rightClickDelay;

    @Shadow
    public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$biteThroughCreature(CallbackInfoReturnable<Boolean> cir)
    {
        if (IndwellingClient.active())
        {
            IndwellingClient.act(IndwellingPayloads.Act.ATTACK);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$actThroughCreature(CallbackInfo ci)
    {
        if (IndwellingClient.active())
        {
            IndwellingClient.act(player.getInventory().getSelectedSlot());
            rightClickDelay = 4;
            ci.cancel();
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$noMiningThroughCreature(boolean down, CallbackInfo ci)
    {
        if (IndwellingClient.active())
            ci.cancel();
    }
}
