package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What has no blood, the {@link VoidHeartTags#BLOODLESS} tag, never takes Bleeding, from a rune, a command or anything else.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityBloodless
{
    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void voidheart$bloodless(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir)
    {
        if (RuneContent.BLEEDING != null && effect.is(RuneContent.BLEEDING) && ((LivingEntity) (Object) this).getType().builtInRegistryHolder().is(VoidHeartTags.BLOODLESS))
            cir.setReturnValue(false);
    }
}
