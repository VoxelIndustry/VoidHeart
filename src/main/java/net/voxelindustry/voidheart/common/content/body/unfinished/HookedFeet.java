package net.voxelindustry.voidheart.common.content.body.unfinished;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What hooked feet do on a wall, on both sides: a player off the ground climbs one they push into, down it with their eyes down, and hangs on sneaking. */
public final class HookedFeet
{
    private static final double TOUCHES = 0.06;

    private HookedFeet()
    {
    }

    public static boolean holds(Player player)
    {
        if (player.onGround() || player.isSpectator() || player.getAbilities().flying || player.isFallFlying() || player.isPassenger()
                || !Unfinished.has(player, Organ.HOOKED_FEET))
            return false;
        return player.horizontalCollision || player.isShiftKeyDown() && touches(player);
    }

    private static boolean touches(Player player)
    {
        return !player.level().noBlockCollision(player, player.getBoundingBox().inflate(TOUCHES, 0, TOUCHES));
    }

    /** How a player on a wall goes on, from how the game would have them. */
    public static Vec3 climb(Player player, Vec3 motion)
    {
        if (!player.horizontalCollision && !player.isShiftKeyDown())
            return motion;
        return new Vec3(motion.x, pace(motion.y, player.isShiftKeyDown(), player.getXRot()), motion.z);
    }

    static double pace(double rising, boolean hangs, float looksDown)
    {
        if (hangs)
            return 0;
        return looksDown > OrganBalance.LOOKS_DOWN_DEGREES ? OrganBalance.CLIMBS_DOWN : Math.max(rising, OrganBalance.CLIMBS);
    }
}
