package net.voxelindustry.voidheart.mixin;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla caps max health at 1024, which would cut off the health a boss gains for its party: the Kernacian Mess stands at 2400 alone. Only the cap is
 * raised, to {@link FightParties#MAX_HEALTH}; nothing else's health changes.
 */
@Mixin(RangedAttribute.class)
public abstract class MixinRangedAttributeMaxHealth
{
    @Shadow
    @Final
    private double minValue;

    @Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
    private void voidheart$partyHealth(double value, CallbackInfoReturnable<Double> cir)
    {
        if (!Double.isNaN(value) && "attribute.name.max_health".equals(((Attribute) (Object) this).getDescriptionId()))
            cir.setReturnValue(Mth.clamp(value, minValue, FightParties.MAX_HEALTH));
    }
}
