package net.voxelindustry.voidheart.common.world.palatine;

import java.util.List;

/**
 * The Ram, the Kernacians' tank, as whole blocks one walks into: two runs of track, the hull between and over them, a cabin inside it three wide reached
 * by the hatch at its back, and the turret on its roof. Ahead is the way its lance points, its middle under the turret. Pure.
 */
public final class RamHull
{
    /** Its hull's ends ahead and behind, and its half width, the tracks counted. */
    public static final int FRONT = 7, BACK = -8, HALF = 4;
    /** The cabin: how far on it runs, how far behind, its half width, its floor and its ceiling over the ground. */
    public static final int CABIN_FRONT = 3, CABIN_HALF = 1, CABIN_FLOOR = 1, CABIN_TOP = 4;
    /** The hull's height, and the turret's, which stands on it. */
    public static final int DECK = 5, TOP = 8;
    static final int TURRET = 2;
    /** The hatch's way in at the back, a step before it. */
    public static final int SILL = BACK - 1;

    private RamHull()
    {
    }

    /** Whether a block of its hull is open: the cabin, and the way into it through its back. */
    public static boolean open(int ahead, int left, int up)
    {
        return Math.abs(left) <= CABIN_HALF && ahead <= CABIN_FRONT && up >= CABIN_FLOOR && up < CABIN_TOP;
    }

    static void body(Wreck ram, List<Wreck.Cell> out)
    {
        for (int ahead = BACK; ahead <= FRONT; ahead++)
        {
            for (int left = -HALF; left <= HALF; left++)
            {
                boolean track = Math.abs(left) >= HALF - 1;
                int top = track ? 3 : ahead >= FRONT - 1 ? 3 + FRONT - ahead : DECK;
                for (int up = 0; up < top; up++)
                {
                    // The block that draws it lies under the cabin's floor
                    if (!open(ahead, left, up) && (ahead != 0 || left != 0 || up != 0))
                        ram.cell(out, ahead, left, up, Wreck.WHOLE);
                }
            }
        }
        // The turret, and a step up to the hatch
        for (int ahead = -TURRET; ahead <= TURRET; ahead++)
        {
            for (int left = -TURRET; left <= TURRET; left++)
            {
                for (int up = DECK; up < TOP; up++)
                    ram.cell(out, ahead, left, up, Wreck.WHOLE);
            }
        }
        for (int left = -CABIN_HALF; left <= CABIN_HALF; left++)
            ram.cell(out, SILL, left, 0, 4);
    }
}
