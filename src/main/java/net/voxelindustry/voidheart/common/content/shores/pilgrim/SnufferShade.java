package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * When the Lamplighter's Snuffer hides its carrier, and how far off a creature hunting them still sees them. Pure, so the numbers are unit tested.
 * <p>
 * Its carrier is shaded where the light round them, feet and head both, is no brighter than {@link #DARKEST}: a moonlit field, a cave, an unlit room.
 * There a creature sees them only within {@link #SEEN_WITHIN} blocks, however far it would otherwise look, and one already hunting them from further loses
 * them. In light they are seen as usual.
 */
public final class SnufferShade
{
    /** The brightest light, block or sky, that still shades a carrier: the overworld's open ground once the sun is down. */
    public static final int    DARKEST     = 7;
    /** How near a creature must come to see a shaded carrier. */
    public static final double SEEN_WITHIN = 4;
    /** Every so many ticks, creatures hunting a shaded carrier from further than {@link #SEEN_WITHIN} lose them. */
    public static final int    LOOK_EVERY  = 10;
    /** How far round a carrier to look for creatures hunting them, past any mob's follow range. */
    public static final double HUNTED_FROM = 64;

    private SnufferShade()
    {
    }

    /** Whether the light at a carrier's feet and head shades them. */
    public static boolean shades(int feetLight, int headLight)
    {
        return Math.max(feetLight, headLight) <= DARKEST;
    }

    /**
     * What share of its usual range a creature looking as far as {@code followRange} sees a shaded carrier at, so it sees them only within
     * {@link #SEEN_WITHIN}. Never more than whole.
     */
    public static double visibility(double followRange)
    {
        return followRange <= SEEN_WITHIN ? 1 : SEEN_WITHIN / followRange;
    }

    /** Whether a creature this far from a shaded carrier, squared, loses them. */
    public static boolean loses(double distanceSqr)
    {
        return distanceSqr > SEEN_WITHIN * SEEN_WITHIN;
    }
}
