package net.voxelindustry.voidheart.client.screen;

/**
 * Where the Tending Bell ring's plates stand around its hub: an inner ring of {@code innerCount} plates starting at the top, and an outer ring of
 * {@code outerCount} turned a sixth so its plates fall between them, or a lone outer plate at the foot. The rings start at their preferred radii and are
 * pushed out, two units at a time, until no plate comes within {@link #MIN_GAP} of another or of the hub, so a long label widens its plates without
 * running them together. Offsets are from the hub's middle, y down.
 */
public record BellRingLayout(int innerCount, int innerWidth, int outerCount, int outerWidth, int plateHeight, int hub, int inner, int outer)
{
    /** The least room left between two plates, or a plate and the hub. */
    public static final int   MIN_GAP    = 4;
    /** Of a turn, how far the outer ring is turned from the inner ring. */
    public static final float OUTER_TURN = 1 / 6F;
    private static final int  STEP       = 2;
    /** Past this the screen can't show it anyway, so pushing stops. */
    private static final int  MAX_RADIUS = 400;

    /** Lays the rings out from their preferred radii, pushed out until every plate stands clear. */
    public static BellRingLayout fit(int innerCount, int innerWidth, int outerCount, int outerWidth, int plateHeight, int hub, int inner, int outer)
    {
        var layout = new BellRingLayout(innerCount, innerWidth, outerCount, outerWidth, plateHeight, hub, inner, outer);
        while (layout.outer < MAX_RADIUS)
        {
            if (layout.innerCrowded())
                layout = layout.radii(layout.inner + STEP, layout.outer + STEP);
            else if (layout.outerCrowded())
                layout = layout.radii(layout.inner, layout.outer + STEP);
            else
                break;
        }
        return layout;
    }

    private BellRingLayout radii(int inner, int outer)
    {
        return new BellRingLayout(innerCount, innerWidth, outerCount, outerWidth, plateHeight, hub, inner, outer);
    }

    public int count(boolean outer)
    {
        return outer ? outerCount : innerCount;
    }

    /** Of a turn from the top, clockwise on screen, where a plate's middle stands. */
    public float turn(boolean outer, int index)
    {
        if (!outer)
            return (float) index / innerCount;
        return outerCount == 1 ? 0.5F : OUTER_TURN + (float) index / outerCount;
    }

    /** A plate's middle, from the hub's. */
    public int[] offset(boolean outer, int index)
    {
        double angle = turn(outer, index) * Math.PI * 2;
        int radius = outer ? this.outer : inner;
        return new int[] { (int) Math.round(Math.sin(angle) * radius), (int) -Math.round(Math.cos(angle) * radius) };
    }

    /** A plate's box from the hub's middle: left, top, right, bottom. */
    public int[] box(boolean outer, int index)
    {
        var middle = offset(outer, index);
        int width = outer ? outerWidth : innerWidth;
        return new int[] { middle[0] - width / 2, middle[1] - plateHeight / 2, middle[0] - width / 2 + width, middle[1] - plateHeight / 2 + plateHeight };
    }

    /** How far the plates reach above and below the hub's middle, the hub's own half at least. */
    public int above()
    {
        int reach = hub / 2;
        for (boolean outer : new boolean[] { false, true })
            for (int index = 0; index < count(outer); index++)
                reach = Math.max(reach, -box(outer, index)[1]);
        return reach;
    }

    public int below()
    {
        int reach = hub / 2;
        for (boolean outer : new boolean[] { false, true })
            for (int index = 0; index < count(outer); index++)
                reach = Math.max(reach, box(outer, index)[3]);
        return reach;
    }

    /** Whether an inner plate comes too near the hub or another inner plate. */
    private boolean innerCrowded()
    {
        int half = hub / 2;
        int[] hubBox = { -half, -half, half, half };
        for (int index = 0; index < innerCount; index++)
        {
            if (near(box(false, index), hubBox))
                return true;
            for (int other = index + 1; other < innerCount; other++)
                if (near(box(false, index), box(false, other)))
                    return true;
        }
        return false;
    }

    /** Whether an outer plate comes too near an inner plate or another outer plate. */
    private boolean outerCrowded()
    {
        for (int index = 0; index < outerCount; index++)
        {
            for (int other = 0; other < innerCount; other++)
                if (near(box(true, index), box(false, other)))
                    return true;
            for (int other = index + 1; other < outerCount; other++)
                if (near(box(true, index), box(true, other)))
                    return true;
        }
        return false;
    }

    /** Whether two boxes come within {@link #MIN_GAP} of each other. */
    static boolean near(int[] first, int[] second)
    {
        return first[0] < second[2] + MIN_GAP && second[0] < first[2] + MIN_GAP && first[1] < second[3] + MIN_GAP && second[1] < first[3] + MIN_GAP;
    }

    /** Whether every plate stands clear of the hub and of each other. */
    public boolean clear()
    {
        return !innerCrowded() && !outerCrowded();
    }
}
