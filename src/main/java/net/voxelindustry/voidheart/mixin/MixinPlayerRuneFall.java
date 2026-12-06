package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.rune.GearRunes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player landing lets their Fall runes answer, whether the landing hurts them or not. A flyer never lands this way.
 */
@Mixin(Player.class)
public class MixinPlayerRuneFall
{
    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void voidheart$runeFall(double fallDistance, float damageModifier, DamageSource damageSource, CallbackInfoReturnable<Boolean> callbackInfo)
    {
        if ((Object) this instanceof ServerPlayer player && !player.getAbilities().mayfly)
            GearRunes.landed(player, fallDistance);
    }
}
