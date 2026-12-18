package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The hole of darkness a thrown spear opens where it lands: how big it is through its life, when it crushes, and how hard it pulls. It opens from a
 * point, holds, pinches a little at each crush, then shrinks back to a point before the spear tears free. The warp spear's hole is the same, wider,
 * longer and reaching further, see {@link Size}.
 */
public final class SpearHole
{
    /**
     * One spear's hole.
     *
     * @param radius    at full size
     * @param ticks     its whole life
     * @param pullRange how far from its middle it draws mobs in
     * @param crush     what each crush deals, through armor
     */
    public record Size(double radius, int ticks, double pullRange, float crush)
    {
    }

    public static final Size VOID = new Size(BlightBalance.HOLE_RADIUS, BlightBalance.HOLE_TICKS, BlightBalance.HOLE_PULL_RANGE, BlightBalance.HOLE_CRUSH_DAMAGE);
    public static final Size WARP = new Size(BlightBalance.WARP_HOLE_RADIUS, BlightBalance.WARP_HOLE_TICKS, BlightBalance.WARP_HOLE_PULL_RANGE,
            BlightBalance.WARP_HOLE_CRUSH_DAMAGE);

    private SpearHole()
    {
    }

    /** Whether the void spear's hole has closed, and the spear can fly back. */
    public static boolean isClosed(int age)
    {
        return isClosed(VOID, age);
    }

    /** Whether the hole has closed, and the spear can fly back. */
    public static boolean isClosed(Size size, int age)
    {
        return age >= size.ticks();
    }

    /** Whether the void spear's hole crushes what is inside on this tick of its life. */
    public static boolean crushesAt(int age)
    {
        return crushesAt(VOID, age);
    }

    /** Whether it crushes what is inside on this tick of its life: every so often while it is fully open. */
    public static boolean crushesAt(Size size, int age)
    {
        return age >= BlightBalance.HOLE_OPEN_TICKS && age < size.ticks() && (age - BlightBalance.HOLE_OPEN_TICKS) % BlightBalance.HOLE_CRUSH_EVERY == 0;
    }

    /** How many crushes it still has to come after this tick of its life, which Fall Through deals all at once. */
    public static int crushesLeft(Size size, int age)
    {
        int left = 0;
        for (int tick = Math.max(age + 1, 0); tick < size.ticks(); tick++)
        {
            if (crushesAt(size, tick))
                left++;
        }
        return left;
    }

    /** How open the void spear's hole is, from 0 a point to 1 its full size, before any pinch. */
    public static float openness(float age)
    {
        return openness(VOID, age);
    }

    /** How open it is, from 0 a point to 1 its full size, before any pinch. */
    public static float openness(Size size, float age)
    {
        if (age < 0 || age >= size.ticks())
            return 0;
        if (age < BlightBalance.HOLE_OPEN_TICKS)
        {
            float t = age / BlightBalance.HOLE_OPEN_TICKS;
            return 1 - (1 - t) * (1 - t);
        }
        float left = size.ticks() - age;
        if (left < BlightBalance.HOLE_CLOSE_TICKS)
        {
            float t = left / BlightBalance.HOLE_CLOSE_TICKS;
            return t * t;
        }
        return 1;
    }

    /** The void spear's hole's size against its full one. */
    public static float scale(float age)
    {
        return scale(VOID, age);
    }

    /** Its size against its full one: how open it is, pinched for a moment after each crush. */
    public static float scale(Size size, float age)
    {
        float open = openness(size, age);
        if (age < BlightBalance.HOLE_OPEN_TICKS)
            return open;
        float sinceCrush = (age - BlightBalance.HOLE_OPEN_TICKS) % BlightBalance.HOLE_CRUSH_EVERY;
        float pinch = sinceCrush < BlightBalance.HOLE_PINCH_TICKS ? 1 - sinceCrush / BlightBalance.HOLE_PINCH_TICKS : 0;
        return open * (1 - BlightBalance.HOLE_PINCH * pinch);
    }

    /** The speed the void spear's hole gives a mob toward it this tick. */
    public static Vec3 pulled(Vec3 offset, Vec3 velocity)
    {
        return pulled(VOID, offset, velocity);
    }

    /**
     * The speed a mob is given toward the hole this tick: most of what it had is lost, so it is drawn straight in rather than swung round, harder the
     * closer it is. Inside the hole it is held near the middle.
     *
     * @param offset   from the mob's middle to the hole's
     * @param velocity the mob's speed now
     * @return its new speed, or the same one when it is out of reach
     */
    public static Vec3 pulled(Size size, Vec3 offset, Vec3 velocity)
    {
        double distance = offset.length();
        if (distance > size.pullRange())
            return velocity;
        if (distance < 1.0E-3)
            return velocity.scale(BlightBalance.HOLE_HOLD);
        var toward = offset.scale(1 / distance);
        if (distance < size.radius())
            return velocity.scale(BlightBalance.HOLE_HOLD).add(toward.scale(Math.min(distance, BlightBalance.HOLE_PULL) * 0.5));
        double strength = BlightBalance.HOLE_PULL * (2 - distance / size.pullRange());
        return velocity.scale(BlightBalance.HOLE_DRAG).add(toward.scale(strength));
    }

    /** Whether a mob is inside the void spear's hole. */
    public static boolean isInside(double distanceFromBox)
    {
        return isInside(VOID, distanceFromBox);
    }

    /** Whether a mob is inside the hole, so it is crushed: its box reaches within the hole's radius of the middle. */
    public static boolean isInside(Size size, double distanceFromBox)
    {
        return distanceFromBox <= size.radius();
    }

    /** How much of the hole is left as it collapses under Fall Through, from 1 to a point, quicker as it goes. */
    public static float collapsing(float age)
    {
        float t = Mth.clamp(age / BlightBalance.FALL_THROUGH_COLLAPSE_TICKS, 0, 1);
        return 1 - t * t;
    }

    /**
     * Whether a missile flying from one point to the next this tick passes through the hole, so one fast enough to cross it between two ticks is still
     * caught. The slack is the missile's own half width.
     */
    public static boolean crosses(Size size, Vec3 center, Vec3 from, Vec3 to, double slack)
    {
        var way = to.subtract(from);
        double length = way.lengthSqr();
        double along = length < 1.0E-9 ? 0 : Mth.clamp(center.subtract(from).dot(way) / length, 0, 1);
        return from.add(way.scale(along)).distanceTo(center) <= size.radius() + slack;
    }
}
