package net.voxelindustry.voidheart.common.content.door;

import net.minecraft.core.Direction;

/**
 * How walking through one door of a linked pair brings someone out of the other: the turn between the two doors' facings is kept, so whichever way
 * they walk in, they come out the matching way, from either side of either door.
 */
public final class DoorCrossing
{
    private DoorCrossing()
    {
    }

    /**
     * The way someone walking this way into a door facing {@code from} comes out of its partner facing {@code to}.
     */
    public static Direction exit(Direction heading, Direction from, Direction to)
    {
        return Direction.from2DDataValue(to.get2DDataValue() + heading.get2DDataValue() - from.get2DDataValue() + 4);
    }

    /**
     * The way someone comes out of the far door after walking into the near one from its {@code side}, the side they stand on, as a door's facing or its
     * opposite. It is the way the far side lies, as a doorway shows it.
     */
    public static Direction seenFrom(Direction side, Direction near, Direction far)
    {
        return exit(side.getOpposite(), near, far);
    }
}
