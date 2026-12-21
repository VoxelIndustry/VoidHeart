package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * The conduits' slow light: drops of light falling down the core of each conduit tube, out of the dark above and on into the abyss, one after
 * another, each tube on a beat of its own. Worked out from the key and the time alone, so every client sees a drop at the same place.
 */
public final class ConduitLight
{
    /** Blocks a second a drop falls: from the world's top to its floor in a little over three minutes. */
    public static final double FALL = 4;
    /** Blocks between one drop and the next down a tube, so a drop passes a place every 40 seconds. */
    public static final double SPACING = 160;
    /** How far above its head a drop's light trails off, and how far below it the light comes in. */
    public static final double TAIL = 28;
    public static final double LEAD = 2;

    private static final long BEAT_SALT = 0x636F6E6475697442L;

    private ConduitLight()
    {
    }

    /** A conduit tube: the middle of its core on x and z, where in its beat its drops fall as a share of the spacing, and its bundle's site. */
    public record Tube(double x, double z, double beat, int siteX, int siteZ)
    {
    }

    /** The tubes of every bundle the frame draws within reach of a place on x and z. A space or a cut may have taken some, so check the land too. */
    public static List<Tube> tubesNear(long key, double x, double z, double reach)
    {
        var tubes = new ArrayList<Tube>();
        int grid = VolumeOrnament.PIER_GRID;
        int a0 = (int) Math.floor((x - reach) / grid);
        int a1 = (int) Math.floor((x + reach) / grid);
        int b0 = (int) Math.floor((z - reach) / grid);
        int b1 = (int) Math.floor((z + reach) / grid);
        for (int a = a0; a <= a1; a++)
        {
            for (int b = b0; b <= b1; b++)
            {
                if (!VolumeOrnament.conduitsDrawn(key, a, b))
                    continue;
                int siteX = a * grid + grid / 2;
                int siteZ = b * grid + grid / 2;
                for (int[] corner : VolumeOrnament.CONDUIT_TUBES)
                {
                    int minX = siteX + corner[0];
                    int minZ = siteZ + corner[1];
                    double beat = PalatineRandom.unit(PalatineRandom.hash(key, BEAT_SALT, minX, minZ));
                    tubes.add(new Tube(minX + VolumeOrnament.CONDUIT_TUBE / 2.0, minZ + VolumeOrnament.CONDUIT_TUBE / 2.0, beat, siteX, siteZ));
                }
            }
        }
        return tubes;
    }

    /** A block of conduit glass in a tube, at its least corner. */
    public static int glassX(Tube tube)
    {
        return (int) Math.floor(tube.x() - VolumeOrnament.CONDUIT_TUBE / 2.0);
    }

    public static int glassZ(Tube tube)
    {
        return (int) Math.floor(tube.z() - VolumeOrnament.CONDUIT_TUBE / 2.0);
    }

    /**
     * The heights of the heads of the drops falling down a tube at a time, highest first: every drop whose light lies in the tube, from just over
     * the world's top to a tail under its floor.
     */
    public static double[] heads(Tube tube, double seconds)
    {
        double top = Palatine.MAX_Y + 1 + LEAD;
        double bottom = Palatine.MIN_Y - TAIL;
        double first = top - floorMod(seconds * FALL + tube.beat() * SPACING, SPACING);
        int count = (int) Math.floor((first - bottom) / SPACING) + 1;
        var heads = new double[Math.max(0, count)];
        for (int i = 0; i < heads.length; i++)
            heads[i] = first - i * SPACING;
        return heads;
    }

    /** How lit a tube is at a height this far above a drop's head: full at the head, coming in over the lead under it and trailing off over the tail. */
    public static double glow(double aboveHead)
    {
        if (aboveHead <= -LEAD || aboveHead >= TAIL)
            return 0;
        if (aboveHead < 0)
        {
            double t = (aboveHead + LEAD) / LEAD;
            return t * t * (3 - 2 * t);
        }
        double t = 1 - aboveHead / TAIL;
        return t * t;
    }

    private static double floorMod(double value, double modulus)
    {
        return value - Math.floor(value / modulus) * modulus;
    }
}
