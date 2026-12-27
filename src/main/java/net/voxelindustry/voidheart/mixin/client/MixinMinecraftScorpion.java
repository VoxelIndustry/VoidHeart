package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.voxelindustry.voidheart.client.scorpion.ScorpionHands;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** With its rider's hands on a scorpion's controls, the attack and use keys work its weapons and nothing the rider holds. */
@Mixin(Minecraft.class)
public class MixinMinecraftScorpion
{
    @Shadow
    private int rightClickDelay;
    @Shadow
    public @Nullable MultiPlayerGameMode gameMode;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$strikeWithScorpion(CallbackInfoReturnable<Boolean> cir)
    {
        if (ScorpionHands.onControls())
        {
            ScorpionHands.clicked(false);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$workScorpion(CallbackInfo ci)
    {
        if (ScorpionHands.onControls())
        {
            ScorpionHands.clicked(true);
            rightClickDelay = 4;
            ci.cancel();
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void voidheart$noMiningFromScorpion(boolean down, CallbackInfo ci)
    {
        if (!ScorpionHands.onControls())
            return;
        // A block half mined as the hands went back on the controls is let go of
        if (gameMode != null)
            gameMode.stopDestroyBlock();
        ci.cancel();
    }
}
