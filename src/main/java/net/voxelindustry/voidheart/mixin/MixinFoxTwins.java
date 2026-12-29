package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenSigns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Foxes breed in a way of their own, so {@link MixinAnimalTwins} misses them. */
@Mixin(targets = "net.minecraft.world.entity.animal.fox.Fox$FoxBreedGoal")
public abstract class MixinFoxTwins
{
    @Inject(method = "breed", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V", shift = At.Shift.AFTER))
    private void voidheart$twins(CallbackInfo info, @Local Fox offspring)
    {
        GardenSigns.bred((ServerLevel) offspring.level(), offspring);
    }
}
