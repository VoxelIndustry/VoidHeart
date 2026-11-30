package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.research.SkinOfTheVoid;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Skin of the Void's flaw away from the void: water drags at its wearer, who keeps only part of their push while swimming, and their breath runs out
 * twice as fast. Water Breathing and Conduit Power still spare them, since a held breath is never spent then.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntitySkin
{
    @ModifyArg(method = "travelInWater", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"),
            index = 0)
    private float voidheart$waterDrags(float speed)
    {
        if ((Object) this instanceof Player player && SkinOfTheVoid.isDragged(player))
            return speed * VoidGrafts.SKIN_WATER_PUSH;
        return speed;
    }

    @Inject(method = "decreaseAirSupply", at = @At("RETURN"), cancellable = true)
    private void voidheart$breathRunsShort(int currentSupply, CallbackInfoReturnable<Integer> info)
    {
        if ((Object) this instanceof Player player && SkinOfTheVoid.isDragged(player))
            info.setReturnValue(VoidGrafts.airAfter(currentSupply, info.getReturnValue(), true));
    }
}
