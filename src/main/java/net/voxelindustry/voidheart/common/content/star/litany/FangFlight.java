package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * How a Stellar Fang flies: always as fast, turning no tighter than a set arc, so it overshoots what it strikes, loops and comes back. Pure, so it is unit
 * tested.
 */
public final class FangFlight
{
    /** Blocks a tick. */
    public static final double SPEED = 1.1;
    /** The most it turns in a tick, in radians. */
    public static final double TURN  = Math.toRadians(18);
    /** How wide the tightest loop it flies is, from its middle. */
    public static final double LOOP  = SPEED / (2 * Math.sin(TURN / 2));
    /** How far a fang sees. */
    public static final double SIGHT = 24;
    /** Ticks it must be clear of a foe before it strikes it again. */
    public static final int    CLEAR = 10;
    /** How near a foe's body it strikes. */
    public static final double GRAZE = 0.3;

    /** Blocks further off a foe counts for each other fang of the cast already after it, so they spread while there are enough. */
    private static final double SHARED      = SIGHT;
    /** And for being the one it struck last, so it goes through several before it comes back. */
    private static final double STRUCK_LAST = 6;
    /** A blow on a face steeper than this, as the share of its speed left along the face, throws it back off rather than along it. */
    private static final double GLANCES     = 0.35;
    private static final double LIFTS_OFF   = 0.25;

    /**
     * A foe in sight of a fang.
     *
     * @param distance how far off it is
     * @param others   how many other fangs of the same cast are after it
     * @param clear    whether the fang may strike it
     * @param last     whether it is the one the fang struck last
     */
    public record Prey(double distance, int others, boolean clear, boolean last)
    {
        double worth()
        {
            // One it can't strike yet is only turned back toward for want of any other
            return distance + others * SHARED + (last ? STRUCK_LAST : 0) + (clear ? 0 : SIGHT * 100);
        }
    }

    private FangFlight()
    {
    }

    /** Which foe it goes after, or -1 for none. */
    public static int pick(List<Prey> preys)
    {
        int best = -1;
        for (int index = 0; index < preys.size(); index++)
        {
            if (best < 0 || preys.get(index).worth() < preys.get(best).worth())
                best = index;
        }
        return best;
    }

    /**
     * Its next step toward a place. One so close beside it that it would only circle it is flown past first, until it has room to turn onto it.
     *
     * @param velocity its last step
     */
    public static Vec3 steer(Vec3 at, Vec3 velocity, Vec3 toward)
    {
        var heading = velocity.normalize();
        var way = toward.subtract(at);
        double along = way.dot(heading), aside = Math.sqrt(Math.max(0, way.lengthSqr() - along * along));
        // Measured in the plane it would turn in, from the middle of its tightest loop on that side
        double ahead = along + LOOP * Math.sin(TURN / 2), off = aside - LOOP * Math.cos(TURN / 2);
        if (ahead * ahead + off * off < (LOOP - GRAZE) * (LOOP - GRAZE))
            return heading.scale(SPEED);
        return turn(heading, way);
    }

    /** Its next step turned toward a direction, by no more than it can. */
    public static Vec3 turn(Vec3 velocity, Vec3 toward)
    {
        var heading = velocity.normalize();
        if (toward.lengthSqr() < 1.0E-8)
            return heading.scale(SPEED);
        var wanted = toward.normalize();
        double angle = Math.acos(Mth.clamp(heading.dot(wanted), -1, 1));
        if (angle <= TURN)
            return wanted.scale(SPEED);
        var side = wanted.subtract(heading.scale(heading.dot(wanted)));
        // Straight behind it, any way round will do: up and over
        if (side.lengthSqr() < 1.0E-8)
        {
            var any = Math.abs(heading.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            side = any.subtract(heading.scale(any.dot(heading)));
        }
        return heading.scale(Math.cos(TURN)).add(side.normalize().scale(Math.sin(TURN))).scale(SPEED);
    }

    /** Its step after it meets a face: along it, a little off it, or thrown back when it came straight on. */
    public static Vec3 skim(Vec3 velocity, Vec3 face)
    {
        double into = velocity.dot(face);
        if (into >= 0)
            return velocity;
        var along = velocity.subtract(face.scale(into));
        var left = along.length() < GLANCES * velocity.length() ? velocity.subtract(face.scale(2 * into)) : along.add(face.scale(LIFTS_OFF * velocity.length()));
        return left.normalize().scale(SPEED);
    }

    /**
     * Where a fang hangs round the staff's head before it leaves, from the head: spread over an arc above it, facing with its bearer.
     *
     * @param right the way to the bearer's right, level
     */
    public static Vec3 hangsAt(int slot, int fangs, Vec3 right)
    {
        double angle = fangs == 1 ? 0 : HANG_ARC * (slot / (fangs - 1D) - 0.5);
        return right.scale(Math.sin(angle) * HANG_RADIUS).add(0, Math.cos(angle) * HANG_RADIUS, 0);
    }

    private static final double HANG_ARC    = Math.toRadians(220);
    private static final double HANG_RADIUS = 0.75;
    /** How long each hangs from when it rises to when it leaves. */
    public static final int     HANGS       = 10;
}
