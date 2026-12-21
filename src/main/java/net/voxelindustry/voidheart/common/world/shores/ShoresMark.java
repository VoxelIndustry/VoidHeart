package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

/**
 * One of a pilgrim's small sites on its dominion's open land, standing over the muster and way bands: cover from the throne's light, a pale urn holding
 * a little, and a harmless taste of its pilgrim's fight. Each pilgrim's family is its own kind; {@link ShoresMarks} sites them. Pure.
 */
public interface ShoresMark
{
    ShoresPilgrim pilgrim();

    /** Its middle, the column it is laid round. */
    int x();

    int z();

    /** The top block of the ground it levels for itself, which it stands on. */
    int feet();

    /** How far from its middle it touches the land at all, its shoulders included. */
    int reach();

    /** The top block of a column once this has levelled it, given its top so far, or that top where it leaves the land alone. */
    int groundTop(int x, int z, int top);

    /** What it puts at a block, or {@link ShoresBuild#EMPTY}. */
    ShoresBuild at(int x, int y, int z);

    /** The height range a column holds built blocks in, low and high inclusive, or null for none. */
    int @Nullable [] builtSpan(int x, int z);

    /** Where its urn stands, as a block position. */
    int[] urn();

    /** Whether a column lies within its reach. */
    default boolean covers(int x, int z)
    {
        long dx = (long) x - x();
        long dz = (long) z - z();
        return dx * dx + dz * dz <= (long) reach() * reach();
    }
}
