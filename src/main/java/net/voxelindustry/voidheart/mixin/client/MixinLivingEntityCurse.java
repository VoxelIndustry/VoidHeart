package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A sleeper's pitch is levelled every tick; a curse that lets the player turn their head in bed keeps the pitch they turned to.
 */
@Mixin(LivingEntity.class)
public class MixinLivingEntityCurse
{
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setXRot(F)V"))
    private boolean voidheart$keepSleeperPitch(LivingEntity entity, float pitch)
    {
        return !((Object) this instanceof LocalPlayer && CurseHooks.turnsSleepingHead());
    }
}
