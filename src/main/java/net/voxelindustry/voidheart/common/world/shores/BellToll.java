package net.voxelindustry.voidheart.common.world.shores;

/**
 * How a Precentor's bell frame's bell tolls once its rope is pulled: three strokes, one at each end of its swing as it builds and dies away, then it
 * hangs still a few minutes before it will swing again. While it tolls the Heralds within reach of it turn to it and for a while watch only toward it.
 * Pure.
 */
public final class BellToll
{
    /** Never tolled. */
    public static final long   NEVER        = Long.MIN_VALUE / 2;
    /** How many times it strikes, and the ticks between strokes, half a swing. */
    public static final int    STROKES      = 3;
    public static final int    STROKE_EVERY = 30;
    /** Its first stroke, a quarter swing in, at the end of its first swing out. */
    public static final int    FIRST        = STROKE_EVERY / 2;
    /** Its last stroke, and how long it swings on after it, dying away. */
    public static final int    LAST         = FIRST + (STROKES - 1) * STROKE_EVERY;
    public static final int    DIES         = 75;
    /** How long it swings in all, from its pull. */
    public static final int    LENGTH       = LAST + DIES;
    /** How long it hangs still after a pull before it will swing again. */
    public static final int    STILL        = 3 * 60 * 20;
    /** How far its swing reaches either way at its height, in degrees. */
    public static final float  SWING        = 28;
    /** How far from the bell the Heralds that hear it stand, how long they watch toward it, and how wide they look round its way, in radians. */
    public static final double REACH        = 64;
    public static final int    WATCH        = 30 * 20;
    public static final double CONE         = Math.toRadians(35);

    private BellToll()
    {
    }

    /** Whether a bell tolled at one time still hangs still at another, so a pull won't swing it. */
    public static boolean still(long tolledAt, long now)
    {
        return now - tolledAt < STILL;
    }

    /** Whether it strikes at a tick from its pull. */
    public static boolean strikes(long age)
    {
        return age >= FIRST && age <= LAST && (age - FIRST) % STROKE_EVERY == 0;
    }

    /** How far it has swung at a time from its pull, in degrees, building over its first swing out and dying away after its last stroke. */
    public static float swing(double age)
    {
        if (age <= 0 || age >= LENGTH)
            return 0;
        double grown = Math.min(1, age / FIRST);
        double dying = age <= LAST ? 1 : 1 - (age - LAST) / DIES;
        double envelope = grown * dying * dying;
        // At the end of a swing, one way then the other, at each stroke
        return (float) (SWING * envelope * Math.sin(Math.PI * age / STROKE_EVERY));
    }

    /** Whether a Herald stands near enough a bell to hear it toll. */
    public static boolean hears(double heraldX, double heraldY, double heraldZ, double bellX, double bellY, double bellZ)
    {
        double dx = heraldX - bellX, dy = heraldY - bellY, dz = heraldZ - bellZ;
        return dx * dx + dy * dy + dz * dz <= REACH * REACH;
    }

    /** Whether a Herald watching toward a bell sees a place, which must lie round the bell's way from it. */
    public static boolean watches(double heraldX, double heraldZ, double bellX, double bellZ, double placeX, double placeZ)
    {
        double toBellX = bellX - heraldX, toBellZ = bellZ - heraldZ;
        double toPlaceX = placeX - heraldX, toPlaceZ = placeZ - heraldZ;
        double bell = Math.hypot(toBellX, toBellZ);
        double place = Math.hypot(toPlaceX, toPlaceZ);
        if (bell < 1 || place < 1)
            return true;
        double cos = (toBellX * toPlaceX + toBellZ * toPlaceZ) / (bell * place);
        return cos >= Math.cos(CONE);
    }
}
