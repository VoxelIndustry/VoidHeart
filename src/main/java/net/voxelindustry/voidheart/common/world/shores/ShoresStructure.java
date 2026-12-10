package net.voxelindustry.voidheart.common.world.shores;

/**
 * Something the pilgrims built on the coast, laid out from the seed alone: it levels the land under it, then puts its blocks over the land. Pure.
 */
public interface ShoresStructure
{
    /**
     * The top block of a column once this has levelled it, given the column's top so far, or that top where it leaves the land alone.
     */
    int groundTop(int x, int z, int top);

    /**
     * What this puts at a block, given its column's own land top, or {@link ShoresBuild#EMPTY} where it leaves the land as it is.
     */
    ShoresBuild at(int x, int y, int z, int land);

    /** The height range a column may hold built blocks in, low and high inclusive, or null for none. */
    int[] builtSpan(int x, int z);

    /** Whether a column is built of the stone nothing breaks. */
    boolean sealed(int x, int z);
}
