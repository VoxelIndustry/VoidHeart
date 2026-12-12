package net.voxelindustry.voidheart.common.world.underway;

/**
 * Something of an armed fort worth opening, standing against a wall in its frame.
 *
 * @param faceAlong  the way its front looks, as a step along the frame
 * @param faceAcross the same, as a step across the frame
 */
public record UnderwayCache(Kind kind, int along, int y, int across, int faceAlong, int faceAcross)
{
    public enum Kind
    {
        /** A section's locker, sealed until nothing is left to guard the section. */
        LOCKER,
        /** A supply crate, which anyone may open. */
        CRATE
    }

    public UnderwaySection section()
    {
        return UnderwaySection.at(y);
    }
}
