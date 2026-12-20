package net.voxelindustry.voidheart.common.world.palatine;

/**
 * One gallery running without end along a row (axis x) or a column (axis z) of nodes. Across it, it keeps its place and width; along it, its floor may step a storey up or down between nodes, climbed by a grand stair at mid-span. Stacked galleries keep their floors.
 *
 * @param line   the row's z or the column's x index of nodes
 * @param offset where its middle lies across the line, from the line
 */
public record Lane(Axis axis, int line, int index, int offset, int width, int storeys, int baseStorey, boolean flat)
{
    private static final long STEP_SALT = 0x6C616E6553746570L;
    private static final double STEP_DOWN = 0.28;
    private static final double STEP_UP = 0.72;

    public enum Axis
    {
        X,
        Z
    }

    /** The first block of its clear width, across the line. */
    public int innerMin()
    {
        return line * Palatine.PITCH + offset - width / 2;
    }

    public int innerMax()
    {
        return innerMin() + width - 1;
    }

    public int outerMin()
    {
        return innerMin() - Palatine.WALL;
    }

    public int outerMax()
    {
        return innerMax() + Palatine.WALL;
    }

    public int middle()
    {
        return line * Palatine.PITCH + offset;
    }

    /** Clear height from its floor to its vault's crown. */
    public int clearHeight()
    {
        return storeys * Palatine.STOREY - Palatine.DECK;
    }

    /** The storey its floor lies on where it passes the node at this index along it. */
    public int storeyAt(long seed, int node)
    {
        if (flat)
            return baseStorey;
        double roll = PalatineRandom.unit(PalatineRandom.hash(seed, STEP_SALT, axis.ordinal(), line, index, node));
        int step = roll < STEP_DOWN ? -1 : roll < STEP_UP ? 0 : 1;
        return Math.clamp(baseStorey + step, Palatine.MIN_STOREY, Palatine.MAX_STOREY - storeys);
    }

    public int floorAt(long seed, int node)
    {
        return Palatine.floorY(storeyAt(seed, node));
    }
}
