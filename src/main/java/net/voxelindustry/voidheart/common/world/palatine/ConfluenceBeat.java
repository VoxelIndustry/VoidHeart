package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * A confluence's slow beat: drops of light fall down its feeders, one after another round its crown, sink through its bulb and gather in its core,
 * which beats twice as the last comes in, and a drop parts down each outflow after it. Worked out from the key and the time alone, each confluence on a
 * beat of its own, so every client sees the same.
 */
public final class ConfluenceBeat
{
    /** Seconds from one beat to the next. */
    public static final double PERIOD = 16;
    /** Seconds between one feeder's drop reaching the core and the next one's, and that each takes to sink there from the bulb's crown. */
    public static final double STAGGER = 0.35;
    public static final double GATHER = 2.2;
    /** Seconds the core takes to swell at a beat and, about, to ebb by two thirds, how long after it the second falls and how strong that one is. */
    public static final double RISE = 0.3;
    public static final double EBB = 1.6;
    public static final double SECOND = 0.9;
    public static final double SECOND_SHARE = 0.65;
    /** What the core keeps between beats. */
    public static final double REST = 0.12;
    /** Seconds after a beat the first outflow's drop parts, and between one outflow's and the next's. */
    public static final double PARTING = 1.4;
    public static final double PARTING_STAGGER = 0.5;

    private static final long BEAT_SALT = 0x636F6E666C426561L;

    /** A tube of a confluence: the middle of its core on x and z, and the heights of its foot and its top. */
    public record Tube(double x, double z, double foot, double top)
    {
    }

    /**
     * What a confluence's light needs of it.
     *
     * @param offset where in its beat it stands at the clock's start, in seconds
     */
    public record Heart(double x, double y, double z, int radius, int core, List<Tube> feeders, List<Tube> outflows, double offset)
    {
        /** Seconds since its last beat. */
        public double since(double seconds)
        {
            double value = seconds + offset;
            return value - Math.floor(value / PERIOD) * PERIOD;
        }

        /** Which beat it last had, counted from the clock's start. */
        public long beats(double seconds)
        {
            return (long) Math.floor((seconds + offset) / PERIOD);
        }
    }

    private ConfluenceBeat()
    {
    }

    /** The confluences whose wells lie within reach of a place on x and z. Settles the spaces round each, so not for a frame or a tick to wait on. */
    public static List<Heart> near(long key, int x, int z, int reach)
    {
        var hearts = new ArrayList<Heart>();
        for (var confluence : Confluence.near(key, x - reach, z - reach, x + reach, z + reach))
        {
            var feeders = new ArrayList<Tube>();
            var outflows = new ArrayList<Tube>();
            int[][] tubes = confluence.tubes();
            double half = VolumeOrnament.CONDUIT_TUBE / 2.0;
            for (int n = 0; n < tubes.length; n++)
            {
                int[] span = confluence.span(n);
                (n < Confluence.FEEDERS ? feeders : outflows).add(new Tube(tubes[n][0] + half, tubes[n][1] + half, span[0], span[1] + 1));
            }
            double offset = PalatineRandom.unit(PalatineRandom.hash(key, BEAT_SALT, confluence.cx(), confluence.cz())) * PERIOD;
            hearts.add(new Heart(confluence.cx(), confluence.cy(), confluence.cz(), confluence.radius(), confluence.core(), List.copyOf(feeders),
                    List.copyOf(outflows), offset));
        }
        return hearts;
    }

    /** How bright the core is so many seconds after a beat, from {@link #REST} to 1. */
    public static double light(double since)
    {
        // Over the last of the beat what is left dies away wholly, so the next begins from rest
        double last = Math.clamp((PERIOD - since) / 2, 0, 1);
        double beat = Math.max(pulse(since), SECOND_SHARE * pulse(since - SECOND)) * last;
        return REST + (1 - REST) * beat;
    }

    private static double pulse(double since)
    {
        if (since <= 0)
            return 0;
        if (since >= RISE)
            return Math.exp(-(since - RISE) / EBB);
        double t = since / RISE;
        return t * t * (3 - 2 * t);
    }

    /** When after a beat a feeder's drop leaves its foot into the bulb. */
    static double enters(int feeder, int feeders)
    {
        return PERIOD - GATHER - (feeders - 1 - feeder) * STAGGER;
    }

    /** The heights of the heads of the drops in a feeder, so many seconds after a beat. */
    public static double[] feederHeads(Heart heart, int feeder, double since)
    {
        var tube = heart.feeders().get(feeder);
        return heads(tube, tube.foot() + (enters(feeder, heart.feeders().size()) - since) * ConduitLight.FALL);
    }

    /** The heights of the heads of the drops in an outflow, so many seconds after a beat. */
    public static double[] outflowHeads(Heart heart, int outflow, double since)
    {
        var tube = heart.outflows().get(outflow);
        return heads(tube, tube.top() + (PARTING + outflow * PARTING_STAGGER - since) * ConduitLight.FALL);
    }

    /** Every drop, a beat's fall apart, whose light lies in a tube, given where one of them lies, lowest first. */
    private static double[] heads(Tube tube, double head)
    {
        double apart = PERIOD * ConduitLight.FALL;
        double lowest = tube.foot() - ConduitLight.TAIL;
        double first = head - Math.floor((head - lowest) / apart) * apart;
        int count = Math.max(0, (int) Math.floor((tube.top() + ConduitLight.LEAD - first) / apart) + 1);
        var heads = new double[count];
        for (int n = 0; n < count; n++)
            heads[n] = first + n * apart;
        return heads;
    }

    /** How far a feeder's drop has sunk from the bulb's crown to its core, 0 to 1, or -1 while none is sinking. */
    public static double gathering(Heart heart, int feeder, double since)
    {
        double t = (since - enters(feeder, heart.feeders().size())) / GATHER;
        // It hangs under the crown before it goes
        return t < 0 || t >= 1 ? -1 : t * t;
    }
}
