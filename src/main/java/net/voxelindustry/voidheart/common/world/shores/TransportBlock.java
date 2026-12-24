package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

/** What the transport wrecked in the sealed dominion is built of; a code packs one with a facing, and for a prop which prop and piece. Pure. */
public enum TransportBlock
{
    /** Never written, so no code is 0. */
    NONE,
    HULL,
    /** Hull burnt round a break or a breach. */
    SCORCHED,
    /** A hull stair rounding the roof's edge. */
    HULL_STAIRS,
    DECK,
    /** A step of a stair between its decks. */
    DECK_STAIRS,
    /** What is left of the bridge's windows. */
    WINDOW,
    /** A spar running from rib to rib of the frame its lift cells hung in. */
    SPAR,
    CANVAS,
    /** The vault's plate, which nothing breaks. */
    VAULT,
    VAULT_TRIM,
    /** The crater's ground fused to black glass. */
    SLAG,
    /** Rock laid bare by the crater. */
    ROCK,
    ATELIER_PROP,
    UNDERWAY_PROP;

    private static final TransportBlock[] VALUES       = values();
    private static final int              KIND_MASK    = 0x3F;
    private static final int              FACING_SHIFT = 6;
    private static final int              PROP_SHIFT   = 12;
    private static final int              PROP_MASK    = 0xFFF;
    private static final int              PIECE_SHIFT  = 24;
    private static final int              PIECE_MASK   = 0x7F;

    public static TransportBlock of(int code)
    {
        return VALUES[code & KIND_MASK];
    }

    /** @return the way it faces, as {@code Compass} counts them: north, east, south, west */
    public static int facing(int code)
    {
        return code >> FACING_SHIFT & 3;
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
        return ordinal();
    }

    /** @param facing where a stair's tall side or a prop's front faces */
    public int code(int facing)
    {
        return ordinal() | facing << FACING_SHIFT;
    }

    public static int of(AtelierProp prop, int piece, int facing)
    {
        return ATELIER_PROP.code(facing) | prop.ordinal() << PROP_SHIFT | piece << PIECE_SHIFT;
    }

    public static int of(UnderwayProp prop, int facing)
    {
        return UNDERWAY_PROP.code(facing) | prop.ordinal() << PROP_SHIFT;
    }

    public boolean isProp()
    {
        return this == ATELIER_PROP || this == UNDERWAY_PROP;
    }
}
