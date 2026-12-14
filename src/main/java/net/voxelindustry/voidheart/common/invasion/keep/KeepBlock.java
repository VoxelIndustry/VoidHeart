package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * What a keep's fortress is built of; a code packs one with a facing, read with {@link #of}, {@link #facing} and {@link #upper}. Pure.
 */
public enum KeepBlock
{
    /** Never written, so no code is 0. */
    NONE,
    /** Cut out: the land there is cleared when its piece lands. */
    AIR,
    /** Under the ground, where nobody sees it. */
    FOUNDATION,
    MASONRY,
    TRIM,
    /** An iron band at a floor's line, the Underway's steel. */
    BAND,
    FLOOR,
    PAVING,
    PILLAR,
    /** A stair, its tall side toward its facing, so it is climbed walking toward it. */
    STAIRS,
    SLAB,
    RAIL,
    /** A slit or a portcullis's teeth. */
    BARS,
    ROOF,
    GRATING,
    /** A wall lamp hung on the wall behind it, facing away from it. Written dark and lit once its piece has landed. */
    LAMP,
    /** A spike standing up in a pit. */
    SPIKE,
    /** An outpost's signal beacon on its tower's roof, feeding its keep. */
    BEACON;

    private static final KeepBlock[] VALUES       = values();
    private static final int         KIND_MASK    = 0x3F;
    private static final int         FACING_SHIFT = 6;
    private static final int         UPPER        = 1 << 8;

    public static KeepBlock of(int code)
    {
        return VALUES[code & KIND_MASK];
    }

    /**
     * @return the way it faces, as {@code Compass} counts them: north, east, south, west
     */
    public static int facing(int code)
    {
        return code >> FACING_SHIFT & 3;
    }

    public static boolean upper(int code)
    {
        return (code & UPPER) != 0;
    }

    /** A code turned clockwise a number of quarters. */
    public static int turned(int code, int quarters)
    {
        return code & ~(3 << FACING_SHIFT) | (facing(code) + quarters & 3) << FACING_SHIFT;
    }

    public int code()
    {
        return code(0, false);
    }

    public int code(int facing)
    {
        return code(facing, false);
    }

    public int code(int facing, boolean upper)
    {
        return ordinal() | (facing & 3) << FACING_SHIFT | (upper ? UPPER : 0);
    }

    /** Whether a walker finds footing on it. */
    public boolean isSolid()
    {
        return this != NONE && this != AIR && this != LAMP && this != SPIKE;
    }
}
