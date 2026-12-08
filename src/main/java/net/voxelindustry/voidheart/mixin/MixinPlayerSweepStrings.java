package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteString;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A sweeping blow cuts a Marionette string it passes through, and with Sweeping Edge may cut more, as well as hurting the bodies around its target.
 */
@Mixin(Player.class)
public class MixinPlayerSweepStrings
{
    @Inject(method = "doSweepAttack", at = @At("HEAD"))
    private void voidheart$sweepStrings(Entity entity, float baseDamage, DamageSource damageSource, float attackStrengthScale, CallbackInfo callbackInfo)
    {
        MarionetteString.sweep((Player) (Object) this, entity);
    }
}
