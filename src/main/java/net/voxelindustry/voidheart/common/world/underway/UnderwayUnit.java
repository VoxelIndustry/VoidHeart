package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import org.jspecify.annotations.Nullable;

/**
 * A working piece of a fort's security, in its frame. Its place in the fort's list of units names it for good.
 *
 * @param faceAlong  the way it looks, as a step along the frame
 * @param faceAcross the same, as a step across the frame
 * @param emergency  whether it runs on the emergency circuit, so an alarm wakes it in a section without power
 * @param refit      what it was refitted with, which makes it an elite, or null for a plain one
 */
public record UnderwayUnit(UnderwayUnitKind kind, int along, int y, int across, int faceAlong, int faceAcross, boolean emergency, @Nullable EliteAffix refit)
{
    public UnderwayUnit(UnderwayUnitKind kind, int along, int y, int across, int faceAlong, int faceAcross, boolean emergency)
    {
        this(kind, along, y, across, faceAlong, faceAcross, emergency, null);
    }

    public UnderwaySection section()
    {
        return UnderwaySection.at(y);
    }

    public UnderwayUnit refitted(EliteAffix refit)
    {
        return new UnderwayUnit(kind, along, y, across, faceAlong, faceAcross, emergency, refit);
    }
}
