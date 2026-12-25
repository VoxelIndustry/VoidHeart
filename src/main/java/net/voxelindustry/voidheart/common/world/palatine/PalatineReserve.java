package net.voxelindustry.voidheart.common.world.palatine;

import org.jspecify.annotations.Nullable;

/**
 * The land far to the east of the halls where nothing is scattered, kept for the places that are one for the whole world and that ways lead to from anywhere in
 * them. Whoever plans the halls asks here what lies past {@link #EDGE}, so the server, the horizon and everything found from the key alone agree on it.
 */
public final class PalatineReserve
{
    private static final int FIRST_NODE = 512;
    /** The first column past the halls. No space, cut, pier or conduit reaches it. */
    public static final int EDGE = Palatine.cellMin(FIRST_NODE);
    /** How far from the edge a space must end, its walls and what hangs about them being thicker than it is. */
    static final int MARGIN = 96;
    /** The cell the forge hangs in, past sight of the halls. */
    public static final NodePos FORGE = new NodePos(FIRST_NODE + 32, 0);
    /** The cell the Seat's foot stands in, past sight of the forge. */
    public static final NodePos SEAT = new NodePos(FIRST_NODE + 96, 0);

    private PalatineReserve()
    {
    }

    /** Whether something reaching this far east would stand past the halls' end. */
    static boolean past(int x)
    {
        return x >= EDGE - MARGIN;
    }

    public static boolean holds(NodePos node)
    {
        return node.i() >= FIRST_NODE;
    }

    /** What stands in a cell of the reserve, or null for a cell of the halls. */
    static @Nullable CellPlan cell(long key, NodePos node)
    {
        if (!holds(node))
            return null;
        if (node.equals(FORGE))
            return ForgeHall.plan();
        return node.equals(SEAT) ? SeatFoot.plan(key) : CellPlan.bare(node);
    }
}
