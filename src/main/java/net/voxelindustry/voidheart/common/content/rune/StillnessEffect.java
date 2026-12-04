package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Held by Stillness: no jump and no sprint, and for a pin, no step either. Attribute modifiers do the holding; the tick only breaks a sprint already under way.
 */
public class StillnessEffect extends MobEffect
{
    public StillnessEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remainingDuration, int amplifier)
    {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        if (entity.isSprinting())
            entity.setSprinting(false);
        return true;
    }
}
