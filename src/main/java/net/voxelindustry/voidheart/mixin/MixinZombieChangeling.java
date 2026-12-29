package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A zombie asleep never drowns into another kind, which would wake it or shed its strain, nor calls others up out of the ground. */
@Mixin(Zombie.class)
public abstract class MixinZombieChangeling
{
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/zombie/Zombie;convertsInWater()Z"))
    private boolean voidheart$keptFromDrowning(boolean converts)
    {
        return converts && !Changelings.asleep((Zombie) (Object) this);
    }

    @ModifyExpressionValue(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isSpawningMonsters()Z"))
    private boolean voidheart$callsNobody(boolean spawning)
    {
        return spawning && !Changelings.asleep((Zombie) (Object) this);
    }
}
