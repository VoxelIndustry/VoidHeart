package net.voxelindustry.voidheart.common.content.palatine.keeper;

import java.util.ArrayDeque;

/**
 * Where a long body's head has been, which the rest of it goes through after. Pure and unit tested.
 */
public final class BodyTrail
{
    private final double length;
    /** Newest first. */
    private final ArrayDeque<double[]> been = new ArrayDeque<>();

    /** @param length how far behind its head it must be known */
    public BodyTrail(double length)
    {
        this.length = length;
    }

    /** Forgets everything and lays it along a track, its head at a length along it. */
    public void lie(PierTrack track, double along)
    {
        been.clear();
        for (double behind = length + 2; behind >= 0; behind -= 0.5)
            lead(track.at(along - behind));
    }

    public void lead(double[] head)
    {
        been.addFirst(head);
        // What the tail has left behind is dropped now and then, as measuring it takes walking the whole of it
        if (been.size() > length * 6)
            trim();
    }

    private void trim()
    {
        double gone = 0;
        double[] last = null;
        int kept = 0;
        for (var at : been)
        {
            if (last != null)
                gone += PierCrossing.distance(last, at);
            last = at;
            kept++;
            if (gone > length + 4)
                break;
        }
        while (been.size() > kept)
            been.removeLast();
    }

    /** Fills places every so many blocks behind its head, the head's own first. */
    public void joints(double spacing, double[][] joints)
    {
        double gone = 0;
        double[] last = null;
        int next = 0;
        for (var at : been)
        {
            if (last != null)
            {
                double piece = PierCrossing.distance(last, at);
                while (next < joints.length && next * spacing <= gone + piece)
                {
                    joints[next] = PierCrossing.lerp(last, at, piece < 1e-9 ? 0 : (next * spacing - gone) / piece);
                    next++;
                }
                gone += piece;
            }
            last = at;
            if (next == joints.length)
                return;
        }
        while (next < joints.length)
            joints[next++] = last == null ? new double[3] : last.clone();
    }
}
