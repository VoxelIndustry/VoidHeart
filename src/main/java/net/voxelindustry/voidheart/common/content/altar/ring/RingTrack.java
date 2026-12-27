package net.voxelindustry.voidheart.common.content.altar.ring;

import java.util.ArrayList;
import java.util.List;

/**
 * The way round the inside of an Accretion Ring that its turning bars slide along, in pixels from the ring's middle: one of its stepped outlines, all
 * straight runs and square corners. Pure, so it is unit tested.
 */
public final class RingTrack
{
    /** The outline the track follows, inside the ring's opening. */
    public static final int REACH = 29;

    /**
     * A straight stretch of a bar, square with the axes.
     */
    public record Run(float x0, float z0, float x1, float z1)
    {
    }

    private record Leg(float x, float z, float dx, float dz, float start, float length)
    {
    }

    private static final List<Leg> LEGS = lay();
    /** The whole way round. */
    public static final float LENGTH = LEGS.getLast().start + LEGS.getLast().length;

    private RingTrack()
    {
    }

    private static List<Leg> lay()
    {
        int step = RingGeometry.STEP;
        int side = REACH - 2 * step;
        // One side and the two steps after it, turned a quarter for each of the other three
        float[][] quarter = { { REACH, -side }, { REACH, side }, { REACH - step, side }, { REACH - step, side + step }, { side, side + step } };
        var corners = new ArrayList<float[]>();
        for (int turn = 0; turn < 4; turn++)
        {
            for (var corner : quarter)
            {
                float x = corner[0], z = corner[1];
                for (int i = 0; i < turn; i++)
                {
                    float was = x;
                    x = -z;
                    z = was;
                }
                corners.add(new float[]{ x, z });
            }
        }
        var legs = new ArrayList<Leg>();
        float start = 0;
        for (int i = 0; i < corners.size(); i++)
        {
            var from = corners.get(i);
            var to = corners.get((i + 1) % corners.size());
            float length = Math.abs(to[0] - from[0]) + Math.abs(to[1] - from[1]);
            legs.add(new Leg(from[0], from[1], Math.signum(to[0] - from[0]), Math.signum(to[1] - from[1]), start, length));
            start += length;
        }
        return List.copyOf(legs);
    }

    private static float wrap(float at)
    {
        float wrapped = at % LENGTH;
        return wrapped < 0 ? wrapped + LENGTH : wrapped;
    }

    private static Leg legAt(float at)
    {
        for (var leg : LEGS)
        {
            if (at < leg.start + leg.length)
                return leg;
        }
        return LEGS.getLast();
    }

    public static float x(float at)
    {
        float wrapped = wrap(at);
        var leg = legAt(wrapped);
        return leg.x + leg.dx * (wrapped - leg.start);
    }

    public static float z(float at)
    {
        float wrapped = wrap(at);
        var leg = legAt(wrapped);
        return leg.z + leg.dz * (wrapped - leg.start);
    }

    /**
     * What a bar covers of the track, cut at each corner so that no two runs overlap: a run fills the corner it comes to and the next starts at its side.
     *
     * @param half half the bar's width
     */
    public static List<Run> runs(float from, float length, float half)
    {
        var runs = new ArrayList<Run>();
        float start = wrap(from);
        float end = start + length;
        for (int lap = 0; lap < 2; lap++)
        {
            for (var leg : LEGS)
            {
                float a = Math.max(start, leg.start + lap * LENGTH) - leg.start - lap * LENGTH;
                float b = Math.min(end, leg.start + leg.length + lap * LENGTH) - leg.start - lap * LENGTH;
                if (b <= a)
                    continue;
                float x0 = leg.x + leg.dx * (a + half), x1 = leg.x + leg.dx * (b + half);
                float z0 = leg.z + leg.dz * (a + half), z1 = leg.z + leg.dz * (b + half);
                float wideX = Math.abs(leg.dz) * half, wideZ = Math.abs(leg.dx) * half;
                runs.add(new Run(Math.min(x0, x1) - wideX, Math.min(z0, z1) - wideZ, Math.max(x0, x1) + wideX, Math.max(z0, z1) + wideZ));
            }
        }
        return runs;
    }
}
