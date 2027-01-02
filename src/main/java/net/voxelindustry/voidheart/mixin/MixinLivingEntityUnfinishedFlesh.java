package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.body.unfinished.HookedFeet;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// How a player with an organ of theirs moves: hooked feet up and down walls, fins through water, where they also breathe
@Mixin(LivingEntity.class)
public class MixinLivingEntityUnfinishedFlesh
{
    @ModifyReturnValue(method = "handleRelativeFrictionAndCalculateMovement", at = @At("RETURN"))
    private Vec3 voidheart$climbs(Vec3 motion)
    {
        return (Object) this instanceof Player player && HookedFeet.holds(player) ? HookedFeet.climb(player, motion) : motion;
    }

    @ModifyExpressionValue(method = "travelInWater", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean voidheart$finned(boolean graced)
    {
        return graced || (Object) this instanceof Player player && Unfinished.has(player, Organ.FINS);
    }

    @ModifyReturnValue(method = "canBreatheUnderwater", at = @At("RETURN"))
    private boolean voidheart$gilled(boolean breathes)
    {
        return breathes || (Object) this instanceof Player player && Unfinished.has(player, Organ.FINS);
    }
}
