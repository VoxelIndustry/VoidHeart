package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Where a two-boned limb bends, its ends given: in the upright plane through both, to the outside and upward, as a spider's knee stands over its hip. Pure
 * and unit tested, so the creature drawn and the one struck agree.
 */
public final class LimbBend
{
    /** Kept short of straight and of folded flat, where the bend's way is lost. */
    private static final double SLACK = 0.02;

    /**
     * The limb's bend.
     *
     * @param out  how far out from the hip the joint stands, along the flat way from hip to foot
     * @param up   how far over the hip it stands
     * @param reach the flat distance the foot is drawn at, the given one unless the bones can't span it
     * @param drop how far under the hip the foot is drawn, the same way
     */
    public record Bend(double out, double up, double reach, double drop)
    {
        /** The upper bone's lean from straight down, in radians, outward positive. */
        public double upperLean()
        {
            return Math.atan2(out, -up);
        }

        /** The lower bone's, from the joint to the foot. */
        public double lowerLean()
        {
            return Math.atan2(reach - out, drop + up);
        }
    }

    private LimbBend()
    {
    }

    /**
     * @param reach how far out from the hip the foot is, flat
     * @param drop  how far under the hip it is
     */
    public static Bend of(double reach, double drop, double upper, double lower)
    {
        double far = Math.hypot(reach, drop);
        double longest = (upper + lower) * (1 - SLACK);
        double shortest = Math.abs(lower - upper) * (1 + SLACK);
        if (far < 1e-6)
        {
            reach = 0;
            drop = shortest;
            far = shortest;
        }
        double drawn = Math.clamp(far, shortest, longest);
        reach *= drawn / far;
        drop *= drawn / far;
        // Along the line from hip to foot, then square off it on its upper, outer side
        double along = (upper * upper - lower * lower + drawn * drawn) / (2 * drawn);
        double off = Math.sqrt(Math.max(0, upper * upper - along * along));
        double wayOut = reach / drawn;
        double wayDown = drop / drawn;
        return new Bend(along * wayOut + off * wayDown, -along * wayDown + off * wayOut, reach, drop);
    }
}
