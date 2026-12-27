package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * How a scorpion's pincers move and what they turn: each thrusts out and snaps shut by turns, and raised in time they turn a blow from ahead. Pure and
 * unit tested.
 */
public final class ScorpionPincers
{
    /** How long a strike is seen, its snap falling at {@link ScorpionBalance#PINCER_LANDS}. */
    public static final int STRIKE_TICKS = 10;
    /** How squarely a blow must come from ahead to be turned. */
    private static final double AHEAD = 0.35;

    private ScorpionPincers()
    {
    }

    /** How far out a striking pincer is, 0 to 1, at a time since its strike began. */
    public static float thrust(float ticks)
    {
        if (ticks <= 0 || ticks >= STRIKE_TICKS)
            return 0;
        if (ticks < PINCER_LANDS)
            return ticks / PINCER_LANDS;
        float back = (ticks - PINCER_LANDS) / (STRIKE_TICKS - PINCER_LANDS);
        return 1 - back * back * (3 - 2 * back);
    }

    /** How wide its claw gapes beyond its idle opening, 1 at most, and under 0 snapped shut. */
    public static float gape(float ticks)
    {
        if (ticks <= 0 || ticks >= STRIKE_TICKS)
            return 0;
        if (ticks < PINCER_LANDS)
            return Mth.sin(ticks / PINCER_LANDS * Mth.PI * 0.6F);
        return ticks < PINCER_LANDS + 3 ? -0.5F : -0.5F * (STRIKE_TICKS - ticks) / (STRIKE_TICKS - PINCER_LANDS - 3);
    }

    /** Where a pincer strikes, from the middle of its feet: 0 the right one, 1 the left. */
    public static Vec3 strikesAt(int side)
    {
        return new Vec3(side == 0 ? -PINCER_ASIDE : PINCER_ASIDE, PINCER_UP, PINCER_AHEAD);
    }

    /** Between the two of them, where they hold what they have hold of. */
    public static Vec3 holdsAt()
    {
        return new Vec3(0, PINCER_UP, PINCER_AHEAD);
    }

    /** How far it hauls itself along the floor in a tick to have a limb between its pincers, turned to it already. */
    public static Vec3 haul(Vec3 at, Vec3 limb)
    {
        var way = limb.subtract(at).multiply(1, 0, 1);
        double far = way.length();
        if (far < 1e-3)
            return Vec3.ZERO;
        return way.scale(Mth.clamp(far - PINCER_AHEAD, -GRIP_HAUL, GRIP_HAUL) / far);
    }

    /** How steeply its arms point up at a limb whose box lies between two heights over its feet, in radians. */
    public static float lift(double low, double high)
    {
        return (float) Math.atan2(Mth.clamp(PINCER_UP, low, high) - PINCER_UP, PINCER_AHEAD - HIP_ALONG[0]);
    }

    /**
     * @param raised how long ago the pincers were raised, under 0 if they aren't
     * @param ahead  the way it faces, a unit vector
     * @param from   the way to where the blow came from
     */
    public static boolean turns(int raised, Vec3 ahead, Vec3 from)
    {
        return raised >= 0 && raised <= PARRY_TICKS && from.lengthSqr() > 1e-6 && from.normalize().dot(ahead) >= AHEAD;
    }
}
