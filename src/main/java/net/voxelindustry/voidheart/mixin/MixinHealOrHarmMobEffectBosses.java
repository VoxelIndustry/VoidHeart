package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Instant Health and Instant Damage do nothing to the {@link VoidHeartTags#IGNORES_HEALING_AND_HARM} tag. A splash or a cloud applies them without
 * asking {@link LivingEntity#canBeAffected}, so they are stopped here, leaving a potion's other effects be.
 */
@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
public abstract class MixinHealOrHarmMobEffectBosses
{
    @Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
    private void voidheart$sparesBossTick(ServerLevel level, LivingEntity entity, int amplifier, CallbackInfoReturnable<Boolean> cir)
    {
        if (voidheart$ignores(entity))
            cir.setReturnValue(true);
    }

    @Inject(method = "applyInstantaneousEffect", at = @At("HEAD"), cancellable = true)
    private void voidheart$sparesBoss(ServerLevel level, Entity source, Entity owner, LivingEntity entity, int amplifier, double scale, CallbackInfo ci)
    {
        if (voidheart$ignores(entity))
            ci.cancel();
    }

    @Unique
    private static boolean voidheart$ignores(LivingEntity entity)
    {
        return entity.getType().builtInRegistryHolder().is(VoidHeartTags.IGNORES_HEALING_AND_HARM);
    }
}
