package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A sweep of the Ferryman's oar as a pilgrim works it: swung down and round in a wide low arc by {@link FerrymanPattern}, striking and throwing away each
 * player its blade passes once a swing, with surf thrown off the blade along its arc. The Ferryman sweeps its own oar; the Precentor sweeps its echo.
 */
final class OarSweep
{
    /** Surf thrown off the blade along its arc, each tick of a swing. */
    private static final int SPRAY = 10;
    private static final int FOAM  = 0xD4D8F4;
    private static final int DARK  = 0x0B0A14;

    private final Set<UUID> struck    = new HashSet<>();
    private int             lastSwing = -1;

    /** Ready for a new sweep. */
    void reset()
    {
        struck.clear();
        lastSwing = -1;
    }

    /**
     * Works the sweep a tick for a pilgrim, with so many swings.
     *
     * @return whether the sweep is done
     */
    boolean tick(Pilgrim pilgrim, ServerLevel level, int ticks, int swings)
    {
        if (ticks == Pilgrim.TELEGRAPH)
            level.playSound(null, pilgrim.getX(), pilgrim.getY() + 2, pilgrim.getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.8F);
        float bearing = FerrymanPattern.swingBearing(ticks, swings);
        if (!Float.isNaN(bearing))
        {
            int swing = FerrymanPattern.swingAt(ticks, swings);
            if (swing != lastSwing)
            {
                // Each swing strikes afresh, and a second sounds as it starts
                struck.clear();
                if (lastSwing >= 0)
                    level.playSound(null, pilgrim.getX(), pilgrim.getY() + 2, pilgrim.getZ(), VoidHeartSounds.FERRYMAN_SWEEP, SoundSource.HOSTILE, 3, 0.9F);
                lastSwing = swing;
            }
            float before = FerrymanPattern.swingBearing(Math.max(ticks - 1, Pilgrim.TELEGRAPH), swings);
            if (Float.isNaN(before) || FerrymanPattern.swingAt(ticks - 1, swings) != swing)
                before = bearing;
            strike(pilgrim, level, before, bearing);
            spray(pilgrim, level, bearing);
        }
        return ticks >= FerrymanPattern.sweepTicks(swings);
    }

    /** Players its blade passed this tick, between two bearings, within its reach and under its sweep, each once a swing. */
    private void strike(Pilgrim pilgrim, ServerLevel level, float from, float to)
    {
        double reach = FerrymanPattern.REACH;
        double below = pilgrim.getY() - FerrymanPattern.SWEEP_BELOW, above = pilgrim.getY() + FerrymanPattern.SWEEP_ABOVE;
        var source = level.damageSources().mobAttack(pilgrim);
        for (Player player : level.getEntitiesOfClass(Player.class, pilgrim.getBoundingBox().inflate(reach + 1, 3, reach + 1)))
        {
            if (player.isSpectator() || player.isCreative() || !player.isAlive() || struck.contains(player.getUUID()))
                continue;
            double dx = player.getX() - pilgrim.getX();
            double dz = player.getZ() - pilgrim.getZ();
            if (dx * dx + dz * dz > reach * reach || player.getY() > above || player.getY() + player.getBbHeight() < below)
                continue;
            if (!FerrymanPattern.between(FerrymanPattern.bearing(dx, dz, pilgrim.getYRot()), from, to))
                continue;
            struck.add(player.getUUID());
            player.hurtServer(level, source, Ferryman.OAR_DAMAGE);
            var away = new Vec3(dx, 0, dz).normalize();
            player.push(new Vec3(away.x * Ferryman.THROW, Ferryman.THROW_UP, away.z * Ferryman.THROW));
            player.syncVelocity = true;
        }
    }

    /** Surf off the blade where it passes, pale foam and the dark it was dipped in. */
    private static void spray(Pilgrim pilgrim, ServerLevel level, float bearing)
    {
        var random = pilgrim.getRandom();
        double reach = FerrymanPattern.REACH;
        double radians = pilgrim.getYRot() * Mth.DEG_TO_RAD;
        // Ahead and to the right of where it faces, as the bearing has them
        double aheadX = -Math.sin(radians), aheadZ = Math.cos(radians);
        double rightX = -Math.cos(radians), rightZ = -Math.sin(radians);
        double dirX = aheadX * Math.cos(bearing) + rightX * Math.sin(bearing);
        double dirZ = aheadZ * Math.cos(bearing) + rightZ * Math.sin(bearing);
        double y = pilgrim.getY() - FerrymanPattern.SWEEP_BELOW / 2;
        var foam = new DustParticleOptions(FOAM, 1.4F);
        var dark = new DustParticleOptions(DARK, 1.6F);
        for (int i = 0; i < SPRAY; i++)
        {
            double along = reach * (0.45 + 0.55 * random.nextDouble());
            level.sendParticles(i % 3 == 0 ? dark : foam, pilgrim.getX() + dirX * along, y + random.nextDouble() * 0.8, pilgrim.getZ() + dirZ * along, 1,
                    0.15, 0.15, 0.15, 0.05);
        }
    }
}
