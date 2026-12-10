package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.voxelindustry.voidheart.common.content.levitation.JumpIntent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes when auto-jump presses jump for the player, so a Levitation Belt lifts only the jumps they make themselves. Auto-jump also fires on the top half of
 * stairs, and lifted, every step up a flight would fling them.
 */
@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayerJumpIntent implements JumpIntent
{
    @Shadow
    public ClientInput input;

    @Unique
    private boolean voidheart$autoJumped;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void voidheart$forgetAutoJump(CallbackInfo info)
    {
        voidheart$autoJumped = false;
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;makeJump()V"))
    private void voidheart$noteAutoJump(CallbackInfo info)
    {
        // Held down as well, the jump is still the player's own
        voidheart$autoJumped = !input.keyPresses.jump();
    }

    @Override
    public boolean voidheart$jumpedOnPurpose()
    {
        return !voidheart$autoJumped && input.keyPresses.jump();
    }
}
