package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Folded out of step by Void: it can neither move nor strike, and a mob loses its way and its quarry until the fold lets go. Attribute modifiers hold the step
 * and the blow; the tick keeps a mob from walking on or aiming.
 */
public class FoldedEffect extends MobEffect
{
    public FoldedEffect(int color)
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
        // No bow drawn, crossbow wound or shield raised while folded, by a player or a mob, as a sin's stagger lets go of them
        if (entity.isUsingItem())
            entity.stopUsingItem();
        if (entity instanceof Mob mob)
        {
            mob.getNavigation().stop();
            mob.setTarget(null);
        }
        return true;
    }
}
