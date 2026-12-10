package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A curse played out in bed keeps its sleeper from counting toward skipping the night until it is over, so morning can't come in the middle of it.
 */
@Mixin(Player.class)
public class MixinPlayerCurse
{
    @Inject(method = "isSleepingLongEnough", at = @At("HEAD"), cancellable = true)
    private void voidheart$heldByCurse(CallbackInfoReturnable<Boolean> callback)
    {
        if ((Object) this instanceof ServerPlayer player && Curses.holdsSleep(player))
            callback.setReturnValue(false);
    }
}
