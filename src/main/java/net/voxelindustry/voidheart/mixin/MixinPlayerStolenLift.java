package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wings and belts are weighed down by as much lift as has been stolen from their wearer. */
@Mixin(Player.class)
public abstract class MixinPlayerStolenLift
{
    @Inject(method = "travel", at = @At("TAIL"))
    private void voidheart$weighedDown(Vec3 input, CallbackInfo info)
    {
        var self = (Player) (Object) this;
        if (!self.getAbilities().flying || self.isPassenger())
            return;
        int taken = StolenLift.taken(self);
        if (taken > 0)
            self.setDeltaMovement(self.getDeltaMovement().add(0, -StolenLift.pull(taken), 0));
    }
}
