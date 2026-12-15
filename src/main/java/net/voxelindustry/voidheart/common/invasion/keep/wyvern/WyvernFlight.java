package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernBalance.*;

/**
 * How a keep's Wyvern flies, apart from the world so it can be tested. It patrols round its keep on a wide circle that swells and shrinks, and goes for a foe
 * on a straight pass over them: a strafing run breathing fire on the ground ahead, a low pass for its rider's lance, or a dive to snatch them up and drop
 * them. Downed, it falls in a tightening spiral.
 */
public final class WyvernFlight
{
    /** How fast it goes round, in radians a tick, how fast its circle swells and shrinks, and how far it looks ahead on it. */
    static final double PATROL_TURN   = 0.0045;
    static final double PATROL_SWELL  = 0.0011;
    static final int    PATROL_AHEAD  = 40;
    static final double PATROL_BOB    = 5;

    /** A straight pass, from where it lines up to where it pulls out. */
    public record Run(Vec3 start, Vec3 end)
    {
        public Vec3 heading()
        {
            var along = end.subtract(start);
            return along.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : along.normalize();
        }
    }

    private WyvernFlight()
    {
    }

    /** Where on its patrol it heads at a time: a little ahead on a circle round its keep, its own by its seed. */
    public static Vec3 patrol(Vec3 keep, long seed, long time)
    {
        double phase = (seed & 0xFFFF) / 65536.0 * Math.PI * 2;
        long ahead = time + PATROL_AHEAD;
        double angle = ahead * PATROL_TURN + phase;
        double swell = 0.5 + 0.5 * Math.sin(ahead * PATROL_SWELL + phase * 1.7);
        double radius = PATROL_NEAR + (PATROL_FAR - PATROL_NEAR) * swell;
        double bob = Math.sin(ahead * PATROL_SWELL * 3 + phase) * PATROL_BOB;
        return new Vec3(keep.x + Math.cos(angle) * radius, keep.y + PATROL_HEIGHT + bob, keep.z + Math.sin(angle) * radius);
    }

    /** The heading over the ground from one place to another, or east when one stands over the other. */
    static Vec3 across(Vec3 from, Vec3 to)
    {
        var flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        return flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
    }

    /** A strafing run over a foe standing at a place, approached from where it flies now. */
    public static Run strafe(Vec3 foe, Vec3 from)
    {
        return pass(foe, from, BREATH_HEIGHT, BREATH_LEAD, BREATH_PAST);
    }

    /** A low pass for its rider's lance. */
    public static Run lance(Vec3 foe, Vec3 from)
    {
        return pass(foe, from, LANCE_HEIGHT, LANCE_LEAD, LANCE_PAST);
    }

    private static Run pass(Vec3 foe, Vec3 from, double height, double lead, double past)
    {
        var heading = across(from, foe);
        var over = foe.add(0, height, 0);
        return new Run(over.subtract(heading.scale(lead)), over.add(heading.scale(past)));
    }

    /** Where its breath strikes the ground, at a height, as it flies a run: ahead of it along its heading. */
    public static Vec3 breathAim(Vec3 at, Vec3 heading, double groundY)
    {
        var flat = new Vec3(heading.x, 0, heading.z);
        flat = flat.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : flat.normalize();
        return new Vec3(at.x + flat.x * BREATH_AHEAD, groundY, at.z + flat.z * BREATH_AHEAD);
    }

    /** Where it carries a catch it seized at a place: high over it, drifted toward its keep. */
    public static Vec3 dropPoint(Vec3 seized, Vec3 keep)
    {
        var toward = new Vec3(keep.x - seized.x, 0, keep.z - seized.z);
        double far = Math.min(CARRY_TOWARD, toward.length());
        var drift = toward.lengthSqr() < 1e-4 ? Vec3.ZERO : toward.normalize().scale(far);
        return seized.add(drift).add(0, DROP_HEIGHT, 0);
    }

    /** Its motion falling downed, a tick on from a motion: turned further round and falling faster, to a limit. */
    public static Vec3 crash(Vec3 motion, int ticks)
    {
        double speed = Math.max(0.25, Math.hypot(motion.x, motion.z));
        double angle = Math.atan2(motion.z, motion.x) + CRASH_TURN;
        double fall = Math.min(CRASH_FALL_MOST, CRASH_FALL + ticks * 0.02);
        return new Vec3(Math.cos(angle) * speed, -fall, Math.sin(angle) * speed);
    }

    /** Whether a place lies within its range of its keep, across. */
    public static boolean inReach(Vec3 keep, Vec3 at)
    {
        double dx = at.x - keep.x, dz = at.z - keep.z;
        return dx * dx + dz * dz <= (double) REACH * REACH;
    }
}
