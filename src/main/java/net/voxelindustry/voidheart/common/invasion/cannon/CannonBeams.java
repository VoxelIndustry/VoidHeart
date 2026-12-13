package net.voxelindustry.voidheart.common.invasion.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;

/**
 * What a Contravoid Cannon's beam does to a breach's sky tear: a tick nearer shut, the clients told every second and at its closing.
 */
public final class CannonBeams
{
    private CannonBeams()
    {
    }

    /**
     * @return whether it closed with this tick
     */
    static boolean beamTear(ServerLevel level, Breach breach)
    {
        net.voxelindustry.voidheart.common.invasion.CannonHooks.beamTear(breach, 1);
        BreachState.get(level).changed();
        boolean closed = breach.isTearClosed();
        if (closed)
        {
            var under = BlockPos.containing(breach.x(), InvasionBalance.SKY_TEAR_HEIGHT - 40, breach.z());
            level.playSound(null, under, SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 32F, 0.3F);
            level.playSound(null, under, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 16F, 0.5F);
            net.voxelindustry.voidheart.common.invasion.BreachRewards.tearClosed(level, breach);
        }
        if (closed || breach.tearBeam() % 20 == 0)
            BreachSkies.syncNow(level);
        return closed;
    }
}
