package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * How a Foundry belt carries what stands on it, apart from the block so it can be worked out without a game.
 */
public final class ConveyorMotion
{
    /**
     * The speed the belt eases a creature toward each tick, before the ground's friction takes its share: about two blocks a second once friction
     * settles, so a walk against it gains about half a walk's ground.
     */
    public static final double SPEED = 0.16;
    /** How much of the gap to that speed it closes each tick: a grip, not a shove, so it eases a creature into its run. */
    public static final double GRIP = 0.6;
    private ConveyorMotion()
    {
    }

    /**
     * The motion after a tick on the belt: the part along it eased toward the belt's speed, never slowed if already faster, and the rest untouched.
     */
    public static Vec3 carried(Vec3 motion, Direction facing)
    {
        double dx = facing.getStepX();
        double dz = facing.getStepZ();
        double along = motion.x * dx + motion.z * dz;
        if (along >= SPEED)
            return motion;
        double push = (SPEED - along) * GRIP;
        return motion.add(dx * push, 0, dz * push);
    }
}
