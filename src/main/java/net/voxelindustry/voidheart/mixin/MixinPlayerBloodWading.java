package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeepersVeil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Black blood a player wades through freely doesn't slow them: they move at what the ground under it gives. Worked out on both sides, since the client
 * moves its own player.
 */
@Mixin(Player.class)
public abstract class MixinPlayerBloodWading
{
    @Inject(method = "getBlockSpeedFactor", at = @At("HEAD"), cancellable = true)
    private void voidheart$wadeBlood(CallbackInfoReturnable<Float> info)
    {
        var player = (Player) (Object) this;
        if (player.getAbilities().flying || player.isFallFlying())
            return;
        var level = player.level();
        var at = player.blockPosition();
        if (WeepersVeil.wades(player, level.getBlockState(at)))
            info.setReturnValue(level.getBlockState(at.below()).getBlock().getSpeedFactor());
    }
}
