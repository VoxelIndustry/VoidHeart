package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * Where an Espalier bears its hosts, pure so that it is unit tested, and the same on both sides: the server seats them there and the client grows its arms to
 * them. In blocks from the foot of its trunk, along the plane it is grown in on x, up on y and ahead of its flat side on z.
 */
public final class EspalierShape
{
    /** Its arms: one low, one high on the other side, and the crown over both. */
    public static final int LOW = 0, HIGH = 1, CROWN = 2, ARMS = 3;

    /** How long it takes to rise between its hosts, in ticks, and the share of that it is out of the ground by before it lifts them. */
    public static final int RISES = 400;
    private static final float LIFTS_FROM = 0.3F;
    /** How long it takes to topple and how long it lies withering after. */
    public static final int TOPPLES = 40, WITHERS = 70;

    /** How high its trunk stands, and its eye over the ground, in blocks. */
    public static final float TALL = 4.9F, EYE = 5.75F;

    /** How long an arm takes from one bearing to the next, in ticks. */
    private static final float DRAWS = 12, HANGS = 12, LIFTS = 30, BARES = 30;

    /** How an arm is borne. */
    public enum Bearing
    {
        /** Its host asleep in its leaves. */
        HELD,
        /** Drawn back before its blow. */
        DRAWN,
        /** Brought down, lying there and lifting again. */
        STRUCK,
        /** Beaten, hanging where a sickle reaches. */
        DROOPING,
        /** Without its host, for good. */
        BARE
    }

    /** The middle under a host. */
    public record Seat(double x, double y, double z)
    {
        public static final Seat FOOT = new Seat(0, 0, 0);

        Seat toward(Seat to, double far)
        {
            return far >= 1 ? to : new Seat(Mth.lerp(far, x, to.x), Mth.lerp(far, y, to.y), Mth.lerp(far, z, to.z));
        }
    }

    private EspalierShape()
    {
    }

    /** Which side of the trunk an arm is on, 1, -1 or 0 for the crown. */
    public static int side(int seed, int arm)
    {
        return arm == CROWN ? 0 : (seed & 1) == arm ? 1 : -1;
    }

    /** From -1 to 1, the same for a seed each time. */
    static float spread(int seed, int salt)
    {
        return (Mth.murmurHash3Mixer(seed * 31 + salt) & 0xFFFF) / 32767.5F - 1;
    }

    /** Where an arm holds its host. */
    public static Seat rest(int seed, int arm)
    {
        double higher = spread(seed, arm) * 0.2, further = spread(seed, arm + 5) * 0.12;
        return switch (arm)
        {
            case LOW -> new Seat(side(seed, arm) * (1.85 + further), 1.2 + higher, 0.1);
            case HIGH -> new Seat(side(seed, arm) * (1.8 + further), 2.5 + higher, 0.1);
            default -> new Seat(0, 3.95 + higher * 0.5, 0.5);
        };
    }

    /** Where a Changeling lies down for the trunk to come up beside it. */
    public static Seat lies(int seed, int arm)
    {
        var rest = rest(seed, arm);
        return arm == CROWN ? new Seat(0, 0, 1.15) : new Seat(rest.x, 0, 0.1);
    }

    /** Where an arm draws back to: up and behind its plane, or in against the trunk for one that runs out along it. */
    private static Seat drawn(Seat rest, Seat aim)
    {
        if (aim.z <= 0)
            return new Seat(rest.x * 0.62, rest.y + 0.45, rest.z);
        return new Seat(rest.x * 0.95, rest.y + 0.6, rest.x == 0 ? rest.z - 0.35 : rest.z - 1.1);
    }

    /** Where a beaten arm hangs. */
    static Seat droops(int seed, int arm)
    {
        var rest = rest(seed, arm);
        return arm == CROWN ? new Seat(0, 0.4, 1.35) : new Seat(rest.x * 0.95, 0.35, 0.3);
    }

    /** Where the end of an arm hangs without its host. */
    private static Seat bare(Seat rest)
    {
        return rest.x == 0 ? new Seat(0, rest.y - 0.15, 0.15) : new Seat(rest.x * 0.8, rest.y - 0.45, 0);
    }

    /**
     * Where an arm is, so long after it took up its bearing.
     *
     * @param start where it was as it did
     * @param aim   where its blow lands, for one drawing back or striking
     */
    public static Seat seat(int seed, int arm, Bearing bearing, float ticks, Seat start, Seat aim)
    {
        var rest = rest(seed, arm);
        return switch (bearing)
        {
            case HELD -> start.toward(rest, ease(ticks / LIFTS));
            case DRAWN -> start.toward(drawn(rest, aim), ease(ticks / DRAWS));
            case STRUCK ->
            {
                if (ticks < EspalierRules.LANDS)
                {
                    float far = Math.max(ticks, 0) / EspalierRules.LANDS;
                    yield start.toward(aim, far * far);
                }
                yield aim.toward(rest, ease((ticks - EspalierRules.LANDS - EspalierRules.STAYS) / EspalierRules.RETURNS));
            }
            case DROOPING -> start.toward(droops(seed, arm), ease(ticks / HANGS));
            case BARE -> start.toward(bare(rest), ease(ticks / BARES));
        };
    }

    /** Where an arm's host is while the tree still rises. */
    public static Seat rising(int seed, int arm, float risen)
    {
        // The low one last, or the trunk would seem to push them up in a row
        float from = LIFTS_FROM + (CROWN - arm) * 0.08F;
        return lies(seed, arm).toward(rest(seed, arm), ease((risen - from) / (1 - from)));
    }

    /** How much of its trunk is out of the ground, so far through its rising. */
    public static float trunk(float risen)
    {
        return ease(risen / 0.85F);
    }

    /** How far over it has toppled, from 0 to 1, falling faster as it goes and settling with a bounce. */
    public static float toppled(float ticks)
    {
        float far = Mth.clamp(ticks / TOPPLES, 0, 1);
        if (far < 0.8F)
            return (far / 0.8F) * (far / 0.8F);
        return 1 - Mth.sin((far - 0.8F) / 0.2F * Mth.PI) * 0.05F;
    }

    /** What is left of it as it withers where it lies, from 1 to 0. */
    public static float left(float ticks)
    {
        return 1 - ease((ticks - TOPPLES - WITHERS * 0.4F) / (WITHERS * 0.6F));
    }

    private static float ease(float far)
    {
        float in = Mth.clamp(far, 0, 1);
        return in * in * (3 - 2 * in);
    }
}
