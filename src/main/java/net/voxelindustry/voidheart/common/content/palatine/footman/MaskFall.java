package net.voxelindustry.voidheart.common.content.palatine.footman;

import java.util.ArrayList;
import java.util.List;

/**
 * How a slain Footman's mask drops from where its face was, bounces, rocks and lies still, face up. Pure and unit tested.
 */
public final class MaskFall
{
    /** Where its middle is as it lets go and as it lies, in blocks over the ground. */
    public static final double FROM = 1.75, LIES = 0.05;
    private static final double GRAVITY = 0.045, KEEPS = 0.42;
    /** How long it hangs in the air after the body under it has started to go. */
    static final int HANGS = 5;
    private static final double SLIDES = 0.55;
    /** The lowest hop still taken. */
    private static final double LEAST = 0.03;

    /** Its hops: when each starts, how fast up. */
    private record Hop(double at, double up, double from)
    {
        double lasts()
        {
            return (up + Math.sqrt(up * up + 2 * GRAVITY * (from - LIES))) / GRAVITY;
        }
    }

    private static final List<Hop> HOPS = hops();

    private MaskFall()
    {
    }

    private static List<Hop> hops()
    {
        var hops = new ArrayList<Hop>();
        var hop = new Hop(HANGS, 0, FROM);
        while (true)
        {
            hops.add(hop);
            double down = hop.lasts() * GRAVITY - hop.up;
            double up = down * KEEPS;
            if (up * up / (2 * GRAVITY) < LEAST)
                return List.copyOf(hops);
            hop = new Hop(hop.at + hop.lasts(), up, LIES);
        }
    }

    /** When it lies still. */
    public static double still()
    {
        var last = HOPS.getLast();
        return last.at + last.lasts();
    }

    /** How high its middle is over the ground. */
    public static double height(double age)
    {
        if (age <= HANGS)
            return FROM;
        for (var hop : HOPS)
        {
            double t = age - hop.at;
            if (t < hop.lasts())
                return Math.max(LIES, hop.from + hop.up * t - GRAVITY * t * t / 2);
        }
        return LIES;
    }

    /** How far on before it, out from the face it hung on, it has slid. */
    public static double slid(double age)
    {
        double t = Math.clamp((age - HANGS) / (still() - HANGS), 0, 1);
        return SLIDES * (1 - (1 - t) * (1 - t));
    }

    /** How far it is tipped onto its back, 0 upright to 1 flat, rocking a little at each hop. */
    public static double tipped(double age)
    {
        double first = HOPS.getFirst().lasts();
        double t = Math.clamp((age - HANGS) / first, 0, 1);
        double rock = age > HANGS + first ? (height(age) - LIES) * 0.9 : 0;
        return t * t * (3 - 2 * t) - rock;
    }

    /** Which time it strikes the ground on a tick, counted from 1, or 0 for none. */
    public static int strikes(int age)
    {
        for (int n = 0; n < HOPS.size(); n++)
            if ((int) Math.ceil(HOPS.get(n).at + HOPS.get(n).lasts()) == age)
                return n + 1;
        return 0;
    }
}
