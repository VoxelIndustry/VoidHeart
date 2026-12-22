package net.voxelindustry.voidheart.common.content.glebe;

import java.util.ArrayList;
import java.util.List;

/**
 * The canes of one block of a thicket's briars, in pixels of it: along its row, up, and through it. Three thick ones climb it and three thin ones cross it, bending once each.
 * Where a cane leaves by a side it shares with another block of the thicket, that one's goes on from the same spot, so the wall reads as one tangle; with
 * no block there it ends in the air. They leave about half the wall open. Pure, and unit tested.
 */
public final class GlebeBriar
{
    /** How thick a climbing cane is and one crossing them, in pixels. */
    public static final int THICK = 2;
    public static final int THIN  = 1;

    /** Climbing canes a block and those crossing it. */
    private static final int CLIMBING = 3;
    private static final int CROSSING = 3;

    /**
     * One cane from its foot to its tip.
     *
     * @param thick how many pixels through it is
     * @param from how far its block has grown, from 0 to 1, when it starts out
     * @param to   and when it is whole
     */
    public record Cane(double[][] points, int thick, float from, float to, long seed)
    {
    }

    private GlebeBriar()
    {
    }

    /**
     * The canes of the block at a place along its row, up, and through it.
     *
     * @param before whether the thicket has a block beside this one at the row's lower end
     */
    public static List<Cane> canes(int along, int y, int line, boolean above, boolean before, boolean after)
    {
        var canes = new ArrayList<Cane>();
        int shuffle = (int) (roll(along, y, line, 90) * 6);
        for (int i = 0; i < CLIMBING; i++)
        {
            var foot = foot(along, y, line, i);
            int to = above ? swapped(i, shuffle) : i;
            var tip = foot(along, y + 1, line, to);
            tip[1] = 16;
            if (!above)
            {
                // Its tip arches over, each to its own height
                tip[1] = 10 + roll(along, y, line, 10 + i) * 5;
                tip[0] = Math.clamp(foot[0] + (roll(along, y, line, 20 + i) - 0.5) * 12, 1, 15);
            }
            var bend = new double[] { bent(foot[0], tip[0], roll(along, y, line, 30 + i), 5), tip[1] * (0.4 + roll(along, y, line, 40 + i) * 0.25),
                    bent(foot[2], tip[2], roll(along, y, line, 50 + i), 4) };
            canes.add(new Cane(new double[][] { foot, bend, tip }, THICK, 0, 1, seed(along, y, line, i)));
        }
        for (int i = 0; i < CROSSING; i++)
        {
            var from = side(along, y, line, i);
            var to = side(along + 1, y, line, i);
            to[0] = 16;
            if (!before)
                from = new double[] { 1.5, Math.max(from[1] - 3, 1), from[2] };
            if (!after)
                to = new double[] { 14.5, Math.max(to[1] - 3, 1), to[2] };
            var bend = new double[] { 6 + roll(along, y, line, 60 + i) * 4, Math.clamp(bent(from[1], to[1], roll(along, y, line, 70 + i), 6), 1.5, 14.5),
                    bent(from[2], to[2], roll(along, y, line, 80 + i), 5) };
            float starts = (float) (bend[1] / 16 * 0.6);
            canes.add(new Cane(new double[][] { from, bend, to }, THIN, starts, starts + 0.4F, seed(along, y, line, 7 + i)));
        }
        return canes;
    }

    /** Where a climbing cane comes up into a block, which is where one of the block under it left. */
    private static double[] foot(int along, int y, int line, int cane)
    {
        return new double[] { 2.7 + cane * 5.3 + (roll(along, y, line, cane) - 0.5) * 3, 0, 8 + (roll(along, y, line, 3 + cane) - 0.5) * 7 };
    }

    /** Where a crossing cane comes in from the block before, which is where that one's left. */
    private static double[] side(int along, int y, int line, int cane)
    {
        return new double[] { 0, 2.8 + cane * 5.2 + (roll(along, y, line, 100 + cane) - 0.5) * 3.5, 8 + (roll(along, y, line, 110 + cane) - 0.5) * 6 };
    }

    private static double bent(double from, double to, double roll, double most)
    {
        return Math.clamp((from + to) / 2 + (roll - 0.5) * most, 1, 15);
    }

    /** Which foot over a block a cane climbs to, one of the six ways three can cross. */
    private static int swapped(int cane, int shuffle)
    {
        return switch (shuffle)
        {
            case 0 -> cane;
            case 1 -> (cane + 1) % 3;
            case 2 -> (cane + 2) % 3;
            case 3 -> cane == 2 ? 2 : 1 - cane;
            case 4 -> cane == 0 ? 0 : 3 - cane;
            default -> 2 - cane;
        };
    }

    private static double roll(int along, int y, int line, int salt)
    {
        return (seed(along, y, line, salt) >>> 11) / (double) (1L << 53);
    }

    private static long seed(int along, int y, int line, int salt)
    {
        long hash = along * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ line * 0x165667B19E3779F9L ^ salt * 0xD6E8FEB86659FD93L;
        hash = (hash ^ hash >>> 30) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 27) * 0x94D049BB133111EBL;
        return hash ^ hash >>> 31;
    }
}
