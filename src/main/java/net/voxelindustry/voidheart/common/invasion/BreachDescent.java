package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * A breach's tentacle on the server: its descent begins the first tick the breach stands at the descent, a groan out of the sky over it, and once the
 * whole descent has passed ({@link TentacleDescent}) its tip docks in the spire, if the spire stands whole: the ribs clamp it in sinew and the ground
 * shakes with the slam. Without a whole spire it hangs searching over the crown until one stands, and docked in one
 * that falls it falls loose over the land ({@link TentacleGrip}, {@link TentacleSlump}). The clients draw it from when it began and whether it
 * docked ({@link BreachSkies}).
 */
public final class BreachDescent
{
    private BreachDescent()
    {
    }

    /**
     * Moves a descending tentacle on by so many ticks, for review, beginning its descent if it hasn't.
     */
    public static void skip(Breach breach, long now, long ticks)
    {
        // Torn loose, it is the wait for a new one that is moved on
        if (breach.isSevered())
        {
            breach.setSeveredAt(breach.severedAt() - ticks);
            return;
        }
        long from = breach.descentFrom() == Long.MIN_VALUE ? now : breach.descentFrom();
        breach.beginDescent(from - ticks);
    }

    /**
     * Docks its tentacle at once, for review: its clamp grows once the spire stands whole.
     */
    public static void dockNow(Breach breach, long now)
    {
        breach.beginDescent(now - TentacleDescent.TOTAL_TICKS);
        breach.dock();
    }

    /**
     * @return whether the breach changed
     */
    static boolean tick(ServerLevel level, BlockPos core, Breach breach)
    {
        // Its sky tear closed, no tentacle lowers from it again
        if (!breach.stage().atLeast(HarvestStage.DESCENT) || breach.isTearClosed())
            return false;
        long now = level.getGameTime();
        // Torn loose, a new one lowers once the breach has waited long enough
        if (breach.isSevered())
        {
            if (now - breach.severedAt() < InvasionBalance.REDESCENT_TICKS)
                return false;
            breach.beginDescent(now);
            level.playSound(null, core.above(60), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 16F, 0.3F);
            return true;
        }
        if (breach.descentFrom() == Long.MIN_VALUE)
        {
            breach.beginDescent(now);
            level.playSound(null, core.above(60), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 16F, 0.3F);
            level.playSound(null, core.above(60), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 8F, 0.3F);
            return true;
        }
        // Docked, it keeps its clamp grown, as when review docks it before the spire has grown
        if (breach.isDocked())
        {
            boolean whole = BreachSpire.whole(breach);
            if (breach.grip().loose() == whole)
            {
                regrip(level, core, breach, whole);
                return true;
            }
            if (breach.grip().loose() && now - breach.grip().since() == TentacleGrip.LOOSEN_TICKS)
                TentacleValves.slammed(level, breach);
            if (now % 100 == 0 && whole)
                BreachSpire.clamp(level, core, breach);
            return false;
        }
        if (!TentacleDescent.docked(now - breach.descentFrom()) || !BreachSpire.whole(breach))
            return false;
        breach.dock();
        BreachSpire.clamp(level, core, breach);
        var dock = core.above(SpirePlan.crownTop(BreachShapes.spire(breach)) + 1);
        level.playSound(null, dock, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8F, 0.4F);
        level.playSound(null, dock, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 8F, 0.4F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.RIB_SINEW.defaultBlockState()), dock.getX() + 0.5, dock.getY(),
                dock.getZ() + 0.5, 80, 2, 1, 2, 0.3);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, dock.getX() + 0.5, dock.getY(), dock.getZ() + 0.5, 1, 0, 0, 0, 0);
        return true;
    }

    /**
     * A rib broken brings the spire down from round its docked tip, which falls loose on the ground until a spire stands whole to clamp it again. Its
     * valves hang on it all the while.
     */
    private static void regrip(ServerLevel level, BlockPos core, Breach breach, boolean held)
    {
        breach.setGrip(breach.grip().turned(!held, level.getGameTime()));
        if (held)
            BreachSpire.clamp(level, core, breach);
        var dock = core.above(SpirePlan.crownTop(BreachShapes.spire(breach)) + 1);
        level.playSound(null, dock, held ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 8F, 0.4F);
        BreachSkies.syncNow(level);
    }
}
