package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * Light running out along the halls' lines from a place of its own, over the breath's slow waves: from a confluence at each of its two beats, steady as
 * a heart, and from a fallen shard at no steady time at all, the lines round it flaring out of step with everything else. Worked out from the key and
 * the time alone. The clients draw it on the land and on the horizon through {@code palatine_breath.glsl}, which takes the same shape from here.
 */
public final class PalatineFlares
{
    /** Blocks a second a flare runs out. */
    public static final double SPEED = 90;
    /** How far a flare runs before it dies away, and the share of that it runs before it starts to. */
    public static final double REACH = 224;
    public static final double WHOLE = 0.25;
    /** Blocks before its front over which the light swells, and behind it over which it ebbs by two thirds. */
    public static final double LEAD = 14;
    public static final double TAIL = 70;
    /** A shard flares once in most of these stretches of seconds, anywhere in them, some hardly and some more than the breath's own crest. */
    static final double STRETCH = 3.5;
    static final double ODDS = 0.7;
    static final double WEAKEST = 0.4;
    static final double STRONGEST = 1.5;
    private static final long SALT = 0x666C617265536861L;

    /** How far two flares have run, and how strong each is, 0 where there is none. */
    public record Fronts(double first, double firstStrength, double second, double secondStrength)
    {
        static final Fronts NONE = new Fronts(0, 0, 0, 0);

        public boolean any()
        {
            return firstStrength > 0 || secondStrength > 0;
        }

        /** How strongly the lines flare so far from the flares' source, 1 as the breath's crest. */
        public double glow(double distance)
        {
            double share = Math.clamp((distance / REACH - WHOLE) / (1 - WHOLE), 0, 1);
            double near = 1 - share * share * (3 - 2 * share);
            return near * Math.max(firstStrength * behind(first - distance), secondStrength * behind(second - distance));
        }
    }

    /** Somewhere flares run out from: a confluence, with its heart, or a fallen shard, with none. */
    public record Source(double x, double y, double z, ConfluenceBeat.Heart heart, long seed)
    {
        public Fronts fronts(double seconds)
        {
            return heart != null ? beating(heart.since(seconds)) : flaring(seed, seconds);
        }
    }

    private PalatineFlares()
    {
    }

    /** Every source within reach of a place on x and z. Settles the spaces round each, so not for a frame or a tick to wait on. */
    public static List<Source> near(long key, int x, int z, int reach)
    {
        var sources = new ArrayList<Source>();
        for (var shard : FallenShard.near(key, x - reach, z - reach, x + reach, z + reach))
            sources.add(new Source(shard.cx(), shard.cy(), shard.cz(), null, PalatineRandom.hash(key, SALT, shard.well().hash())));
        for (var heart : ConfluenceBeat.near(key, x, z, reach))
            sources.add(new Source(heart.x(), heart.y(), heart.z(), heart, 0));
        return sources;
    }

    /** How bright the light is so many blocks behind a front, below 0 before it. */
    static double behind(double blocks)
    {
        if (blocks <= -LEAD)
            return 0;
        if (blocks >= 0)
            return Math.exp(-blocks / TAIL);
        double t = 1 + blocks / LEAD;
        return t * t * (3 - 2 * t);
    }

    private static Fronts beating(double since)
    {
        double second = since - ConfluenceBeat.SECOND;
        // Past this the last of it has run out of reach
        if (second * SPEED > REACH + TAIL * 5)
            return Fronts.NONE;
        return new Fronts(since * SPEED, 1, Math.max(0, second) * SPEED, second < 0 ? 0 : ConfluenceBeat.SECOND_SHARE);
    }

    private static Fronts flaring(long seed, double seconds)
    {
        long now = (long) Math.floor(seconds / STRETCH);
        double[] runs = new double[2];
        double[] strengths = new double[2];
        int found = 0;
        // The last two, which between them outlast all that any before them still shows
        for (long stretch = now; stretch > now - 3 && found < 2; stretch--)
        {
            if (PalatineRandom.unit(PalatineRandom.hash(seed, stretch, 0)) >= ODDS)
                continue;
            double age = seconds - (stretch + PalatineRandom.unit(PalatineRandom.hash(seed, stretch, 1))) * STRETCH;
            if (age < 0)
                continue;
            runs[found] = age * SPEED;
            strengths[found] = WEAKEST + (STRONGEST - WEAKEST) * PalatineRandom.unit(PalatineRandom.hash(seed, stretch, 2));
            found++;
        }
        return new Fronts(runs[0], strengths[0], runs[1], strengths[1]);
    }
}
