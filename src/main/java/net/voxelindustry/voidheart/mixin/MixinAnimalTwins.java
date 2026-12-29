package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenSigns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Creatures bred by a garden showing Teeming bear twins. */
@Mixin(Animal.class)
public abstract class MixinAnimalTwins
{
    @Inject(method = "spawnChildFromBreeding", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V", shift = At.Shift.AFTER))
    private void voidheart$twins(ServerLevel level, Animal partner, CallbackInfo info, @Local AgeableMob offspring)
    {
        GardenSigns.bred(level, offspring);
    }
}
