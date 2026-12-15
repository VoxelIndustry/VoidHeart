package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Lava, fire blocks and magma don't hurt a boss, so a pit of them under it is only a floor
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityTerrainFire
{
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void voidheart$terrainFire(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir)
    {
        if (TerrainFire.isTerrainFire(source) && TerrainFire.shrugsOff((LivingEntity) (Object) this))
            cir.setReturnValue(false);
    }
}
