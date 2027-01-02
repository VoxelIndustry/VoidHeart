package net.voxelindustry.voidheart.common.content.body;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/** Who a creature is after, whether it goes by goals or by a brain. */
public final class Hunts
{
    private Hunts()
    {
    }

    public static boolean isAfter(Mob mob, LivingEntity hunted)
    {
        return mob.getTarget() == hunted || mob.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, hunted);
    }

    public static void turn(Mob mob, LivingEntity to)
    {
        mob.setTarget(to);
        var brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED))
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, to);
        if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED))
            brain.setMemory(MemoryModuleType.ANGRY_AT, to.getUUID());
    }

    public static void drop(Mob mob)
    {
        mob.setTarget(null);
        mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
        mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }
}
