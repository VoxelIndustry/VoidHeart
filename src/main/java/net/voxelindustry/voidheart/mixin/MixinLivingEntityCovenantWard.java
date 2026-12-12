package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// A Covenant Banner standing near a player of its covenant takes part of each blow dealt them
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityCovenantWard
{
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float voidheart$covenantWard(float amount, ServerLevel level, DamageSource source)
    {
        return CovenantBanner.ward(level, (LivingEntity) (Object) this, source, amount);
    }
}
