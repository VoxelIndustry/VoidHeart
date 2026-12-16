package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplightersSnuffer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A carrier of the Lamplighter's Snuffer shaded by the dark is seen by a mob looking for a target only from a few blocks away: the game scales how far a
 * mob sees a target by this, as it does for an invisible one. A creature carrying a fed Shade graft is seen the same way.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntitySnufferShade
{
    @Inject(method = "getVisibilityPercent", at = @At("RETURN"), cancellable = true)
    private void voidheart$snufferShade(ServerLevel level, @Nullable Entity looker, CallbackInfoReturnable<Double> info)
    {
        double shade = Math.min(LamplightersSnuffer.visibility((LivingEntity) (Object) this, looker),
                net.voxelindustry.voidheart.common.content.abomination.Grafts.visibility((LivingEntity) (Object) this, looker));
        if (shade < 1)
            info.setReturnValue(info.getReturnValueD() * shade);
    }
}
