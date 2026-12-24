package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// A palatine keeper's mask, on whoever strikes or whoever is struck, weighs the blow before anything else does
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityKeeperMasks
{
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float voidheart$keeperMasks(float amount, ServerLevel level, DamageSource source)
    {
        return KeeperMasks.weigh(level, (LivingEntity) (Object) this, source, amount);
    }
}
