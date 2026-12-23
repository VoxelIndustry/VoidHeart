package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import org.jspecify.annotations.Nullable;

/**
 * Drowsy, from a ripe Soporific glebe: a mob sees nobody further off than {@link GlebeBalance#DROWSY_SIGHT} blocks and loses whoever it hunted from further.
 * Whoever struck it lately it still knows of, so that it can't be shot at leisure. It does nothing to a player.
 */
public class DrowsyEffect extends MobEffect
{
    public DrowsyEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    /** Whether a creature can make another out, for all its drowsiness. */
    public static boolean sees(LivingEntity looker, LivingEntity target)
    {
        if (!(looker instanceof Mob) || !looker.hasEffect(VoidHeartEffects.DROWSY))
            return true;
        return looker.distanceToSqr(target) <= GlebeBalance.DROWSY_SIGHT * GlebeBalance.DROWSY_SIGHT
                || looker.getLastHurtByMob() == target && looker.tickCount - looker.getLastHurtByMobTimestamp() < GlebeBalance.DROWSY_MINDS_BLOW;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        if (!(entity instanceof Mob mob))
            return true;
        if (lost(mob, mob.getTarget()))
            mob.setTarget(null);
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && lost(mob, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)))
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        return true;
    }

    private static boolean lost(Mob mob, @Nullable LivingEntity target)
    {
        return target != null && !sees(mob, target);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
    {
        return duration % GlebeBalance.DROWSY_LOOK_EVERY == 0;
    }
}
