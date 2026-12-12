package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BatonBeat;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorsBaton;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The Precentor's Baton strikes blows on the beat harder, weighing each as it is struck and keeping it only once it lands
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityBatonBeat
{
    @Unique
    private BatonBeat.@Nullable Keep voidheart$batonBlow;

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float voidheart$batonDamage(float amount, ServerLevel level, DamageSource source)
    {
        voidheart$batonBlow = PrecentorsBaton.weigh((LivingEntity) (Object) this, source);
        return voidheart$batonBlow == null ? amount : amount * BatonBeat.multiplier(voidheart$batonBlow.chain());
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void voidheart$batonLanded(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> info)
    {
        var blow = voidheart$batonBlow;
        voidheart$batonBlow = null;
        if (blow != null && info.getReturnValueZ())
            PrecentorsBaton.landed((LivingEntity) (Object) this, source, blow);
    }
}
