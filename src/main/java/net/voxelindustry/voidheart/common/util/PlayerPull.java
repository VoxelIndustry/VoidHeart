package net.voxelindustry.voidheart.common.util;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Draws a player along without taking their own steps from them: what they would go on with is sent back to them with a little more toward somewhere. */
public final class PlayerPull
{
    private static final double GROUND = 0.546, AIR = 0.91, FALL = 0.08, DRAG = 0.98;

    private PlayerPull()
    {
    }

    /**
     * Draws a player toward a place for one tick.
     *
     * @param strength blocks a tick gained this tick, a tenth being about what sprinting gives
     */
    public static void toward(ServerPlayer player, Vec3 to, double strength)
    {
        var way = to.subtract(player.position());
        if (way.lengthSqr() < 1e-4)
            return;
        var known = player.getKnownMovement();
        double keeps = player.onGround() ? GROUND : AIR;
        double up = player.onGround() ? 0 : (known.y - FALL) * DRAG;
        player.setDeltaMovement(new Vec3(known.x * keeps, up, known.z * keeps).add(way.normalize().scale(strength)));
        player.syncVelocity = true;
    }
}
