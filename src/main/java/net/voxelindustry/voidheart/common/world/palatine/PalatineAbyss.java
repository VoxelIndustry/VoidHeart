package net.voxelindustry.voidheart.common.world.palatine;

/**
 * The abyss under the halls: below its top a green-black murk closes in round whoever sinks into it, the land's fog drawing in and the horizon
 * swallowed first, until at the world's floor it swallows them too.
 */
public final class PalatineAbyss
{
    /** Blocks the fog starts and ends at once sunk to the world's floor. */
    public static final float FLOOR_FOG_START = 0;
    public static final float FLOOR_FOG_END = 20;
    /** The murk's colour, the abyss's underglow seen from inside it. */
    public static final int MURK = 0x03100B;
    /** How sunk one is once the horizon is wholly swallowed, well before the land round them is. */
    public static final double HORIZON_SWALLOWED = 0.3;

    private PalatineAbyss()
    {
    }

    /** How far sunk into the abyss a height is: none at its top or over it, wholly at the world's floor, easing in and out. */
    public static double sunk(double y)
    {
        double t = Math.clamp((Palatine.ABYSS_TOP - y) / (Palatine.ABYSS_TOP - Palatine.MIN_Y), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** A fog distance, the land's, drawn in toward the floor's as one sinks, never further than it was. */
    public static float fog(float land, float floor, double sunk)
    {
        return Math.min(land, (float) (land + (floor - land) * sunk));
    }

    /** How much of the horizon the murk has swallowed, all of it well before the floor. */
    public static float horizonMurk(double sunk)
    {
        double t = Math.clamp(sunk / HORIZON_SWALLOWED, 0, 1);
        return (float) (t * t * (3 - 2 * t));
    }

    /** Whether the abyss swallows whatever has sunk to this height. */
    public static boolean swallows(double y)
    {
        return y < Palatine.MIN_Y;
    }
}
