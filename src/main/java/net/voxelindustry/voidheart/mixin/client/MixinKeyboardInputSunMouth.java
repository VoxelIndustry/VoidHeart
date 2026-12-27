package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.voxelindustry.voidheart.common.content.star.litany.MouthMaking;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever holds a Furious Sun Mouth open can only creep, on foot, afloat or in flight, and neither jumps nor sprints. Their keys are damped rather than their speed, which would
 * narrow their view with it, and {@link MixinLocalPlayerSunMouth} damps their sinking in flight, which no key measures.
 */
@Mixin(KeyboardInput.class)
public abstract class MixinKeyboardInputSunMouth extends ClientInput
{
    @Inject(method = "tick", at = @At("TAIL"))
    private void voidheart$creep(CallbackInfo info)
    {
        var player = Minecraft.getInstance().player;
        if (player == null || SunMouth.heldBy(player) == null)
            return;
        keyPresses = new Input(keyPresses.forward(), keyPresses.backward(), keyPresses.left(), keyPresses.right(), false, keyPresses.shift(), false);
        moveVector = moveVector.scale(MouthMaking.CREEP);
    }
}
