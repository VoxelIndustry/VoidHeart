package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.mob.Talons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player in a Lammergeier's or a Wyvern's talons can't let go by sneaking: only a blow makes it open them.
 */
@Mixin(Player.class)
public class MixinPlayerCarried
{
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void voidheart$heldInTalons(CallbackInfoReturnable<Boolean> callback)
    {
        if (Talons.held((Player) (Object) this))
            callback.setReturnValue(false);
    }
}
