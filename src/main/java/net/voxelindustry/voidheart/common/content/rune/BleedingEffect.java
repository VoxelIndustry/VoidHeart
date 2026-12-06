package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Suffering's open wound: it bleeds each second the wounded moves, and is quiet while it keeps still.
 */
public class BleedingEffect extends MobEffect
{
    /** Below this much ground covered in a tick, the wounded is keeping still. */
    private static final double STILL = 0.01;

    public BleedingEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int remainingDuration, int amplifier)
    {
        return remainingDuration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        // Effects tick before the creature moves, so xo still equals x here; a mob's motion and a player's last reported step say whether it moves
        var moved = entity.getKnownMovement();
        if (moved.horizontalDistanceSqr() > STILL * STILL || entity.isSprinting())
            entity.hurtServer(level, level.damageSources().magic(), RuneBalance.BLEED_DAMAGE * (amplifier + 1));
        return true;
    }
}
