package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * Where a keep's fortress means one of its army or its arms to stand once the piece holding it has risen, relative to the tear's column at the ground's
 * level, feet at {@code y}. Pure.
 *
 * @param piece  the index of the piece it stands in, which must have risen before it is manned
 * @param facing the way it looks, as {@code Compass} counts them
 */
public record KeepPost(Kind kind, KeepStage stage, int piece, int x, int y, int z, int facing)
{
    public enum Kind
    {
        /** A sentry on a wall walk. */
        SENTRY,
        /** A guard holding a gate. */
        GATE_GUARD,
        /** A halberdier in one of the keep's halls. */
        HALL,
        /** A knight waiting in the top chamber or the barracks. */
        KNIGHT,
        BALLISTA,
        TURRET,
        /** A siege ram's shed in the forge yard. */
        RAM,
        /** A bay of the hangar, where a wyvern is assembled. */
        WYVERN_BAY
    }
}
