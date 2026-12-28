package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.voxelindustry.voidheart.common.content.rune.PetArmorRunes;
import net.voxelindustry.voidheart.common.content.rune.mark.PetMarks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A tamed creature landing lets the Fall rune on its armor and its Graven Mark answer, whether the landing hurts it or not. Horses and llamas take their
 * falls without the living entity's own, so each is watched.
 */
@Mixin({LivingEntity.class, AbstractHorse.class, Llama.class})
public class MixinLivingEntityPetRuneFall
{
    @Inject(method = "causeFallDamage", at = @At("HEAD"))
    private void voidheart$petRuneFall(double fallDistance, float damageModifier, DamageSource damageSource, CallbackInfoReturnable<Boolean> callbackInfo)
    {
        if ((Object) this instanceof OwnableEntity)
        {
            PetArmorRunes.landed((LivingEntity) (Object) this, fallDistance);
            PetMarks.landed((LivingEntity) (Object) this, fallDistance);
        }
    }
}
