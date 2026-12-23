package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The Pallbearer's Mask, of the keeper that goes by its ears. Sneaking, its wearer makes no noise whatever they do, not to a sculk sensor, a Warden or a
 * keeper; and their blow by hand on a creature that hasn't noticed them lands far harder ({@link UnheardBlow}). A creature has noticed whoever it hunts
 * and whoever struck it lately.
 */
public final class PallbearersMask
{
    private static final int INK = 14;

    private PallbearersMask()
    {
    }

    public static boolean hushed(Player player)
    {
        return player.isSteppingCarefully() && KeeperMasks.wears(player, KeeperMask.PALLBEARER);
    }

    /** Whether a creature knows someone is there to be fought. */
    public static boolean noticed(LivingEntity creature, LivingEntity by)
    {
        if (creature.getLastHurtByMob() == by)
            return true;
        if (creature instanceof PalatineKeeper keeper && !keeper.isCalm())
            return true;
        return creature instanceof Mob mob && (mob.getTarget() == by || mob.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, by));
    }

    static float weigh(ServerLevel level, LivingEntity struck, DamageSource source, float amount)
    {
        if (!(source.getEntity() instanceof ServerPlayer striker) || source.getDirectEntity() != striker || !(struck instanceof Mob) || !struck.isAlive()
                || !KeeperMasks.wears(striker, KeeperMask.PALLBEARER) || noticed(struck, striker))
            return amount;
        double y = struck.getY() + struck.getBbHeight() * 0.6;
        level.sendParticles(ParticleTypes.SQUID_INK, struck.getX(), y, struck.getZ(), INK, struck.getBbWidth() * 0.3, struck.getBbHeight() * 0.2,
                struck.getBbWidth() * 0.3, 0.04);
        level.playSound(null, struck.getX(), y, struck.getZ(), VoidHeartSounds.PALLBEARERS_MASK_FELL, SoundSource.PLAYERS, 1,
                0.95F + striker.getRandom().nextFloat() * 0.1F);
        return UnheardBlow.weigh(amount);
    }
}
