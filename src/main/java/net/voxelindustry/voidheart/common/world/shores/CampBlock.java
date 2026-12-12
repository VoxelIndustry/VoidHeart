package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

/** What the sealed dominion's camp is built of; a code packs one with a facing, a half, and for a prop which prop and piece. Pure. */
public enum CampBlock
{
    /** Never written, so no code is 0. */
    NONE,
    DECK,
    POLE,
    CANVAS,
    CANVAS_STAIRS,
    CANVAS_SLAB,
    CAMPFIRE,
    /** A log lying for a seat, along its facing. */
    LOG,
    ATELIER_PROP,
    UNDERWAY_PROP;

    private static final CampBlock[] VALUES       = values();
    private static final int         KIND_MASK    = 0x3F;
    private static final int         FACING_SHIFT = 6;
    private static final int         UPPER        = 1 << 8;
    private static final int         PROP_SHIFT   = 12;
    private static final int         PROP_MASK    = 0xFFF;
    private static final int         PIECE_SHIFT  = 24;
    private static final int         PIECE_MASK   = 0x7F;

    public static CampBlock of(int code)
    {
        return VALUES[code & KIND_MASK];
    }

    /** @return the way it faces, as {@code Compass} counts them: north, east, south, west */
    public static int facing(int code)
    {
        return code >> FACING_SHIFT & 3;
    }

    public static boolean upper(int code)
    {
        return (code & UPPER) != 0;
    }

    public static int prop(int code)
    {
        return code >> PROP_SHIFT & PROP_MASK;
    }

    public static int piece(int code)
    {
        return code >> PIECE_SHIFT & PIECE_MASK;
    }

    public int code()
    {
        return code(0, false);
    }

    /** @param facing where a stair's tall side or a prop's front faces, or along what a log lies */
    public int code(int facing, boolean upper)
    {
        return ordinal() | facing << FACING_SHIFT | (upper ? UPPER : 0);
    }

    public static int of(AtelierProp prop, int piece, int facing)
    {
        return ATELIER_PROP.code(facing, false) | prop.ordinal() << PROP_SHIFT | piece << PIECE_SHIFT;
    }

    public static int of(UnderwayProp prop, int facing)
    {
        return UNDERWAY_PROP.code(facing, false) | prop.ordinal() << PROP_SHIFT;
    }
}
