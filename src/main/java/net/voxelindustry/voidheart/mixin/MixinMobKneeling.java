package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A creature on its knees before somebody with The Bearing does nothing of its own, and one that sees them near won't fight them. */
@Mixin(Mob.class)
public abstract class MixinMobKneeling
{
    @Shadow
    @Final
    protected GoalSelector goalSelector;
    @Shadow
    @Final
    protected GoalSelector targetSelector;

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void voidheart$kneels(CallbackInfo info)
    {
        if (Bearing.holds((Mob) (Object) this, goalSelector, targetSelector))
            info.cancel();
    }

    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean voidheart$spares(boolean attacks, LivingEntity target)
    {
        return attacks && !Bearing.spares((Mob) (Object) this, target);
    }

    @Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
    private void voidheart$hushed(CallbackInfo info)
    {
        if (Bearing.isKneeling((Mob) (Object) this))
            info.cancel();
    }

    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;canPickUpLoot()Z"))
    private boolean voidheart$leavesItLying(boolean picks)
    {
        return picks && !Bearing.isKneeling((Mob) (Object) this);
    }
}
