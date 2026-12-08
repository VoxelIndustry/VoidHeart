package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// An elite's blows land harder, whether they come from its attack, a shot or a spell of its own
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityElites
{
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float voidheart$eliteDamage(float amount, ServerLevel level, DamageSource source)
    {
        return EliteMobs.modifyOutgoing(source, amount);
    }
}
