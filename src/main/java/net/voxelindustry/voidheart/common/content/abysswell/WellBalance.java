package net.voxelindustry.voidheart.common.content.abysswell;

/**
 * The Abyss Well's numbers, guesses to tune in play.
 */
public final class WellBalance
{
    /** How long a search takes at full feed, in ticks. */
    public static final int  SEARCH_TICKS          = 2 * 60 * 20;
    /** What a tick of search takes. */
    public static final long SEARCH_ENERGY         = 400;
    public static final int  SEARCH_VOID           = 10;
    public static final int  SEARCH_CONTRAVOID     = 3;
    /** What a tick of standing portal takes. */
    public static final long HOLD_ENERGY           = 200;
    /** What a well keeps of each essence, some seconds of search, filled by its relays whether it searches or not. */
    public static final int  VOID_KEPT             = 2_000;
    public static final int  CONTRAVOID_KEPT       = 600;

    /** How long a starved search stands still before it starts coming undone, and how many ticks of it each tick then undoes. */
    public static final int  STILL_TICKS           = 30 * 20;
    public static final int  UNDOING               = 2;
    /** How long a portal stands unfed before it shuts. */
    public static final int  STARVED_TICKS         = 5 * 20;

    /** The maze fading and lines joining the astras, the constellation held, the mirror falling in on itself, the dark after, the portal opening. */
    public static final int  FADE_TICKS            = 40;
    public static final int  HELD_TICKS            = 20;
    public static final int  COLLAPSE_TICKS        = 14;
    public static final int  DARK_TICKS            = 6;
    public static final int  OPENING_TICKS         = 20;
    public static final int  CLOSING_TICKS         = 20;

    /** How often the heart checks that its well still stands, and how long the preview of one still to build shows, in ticks. */
    public static final int  STRUCTURE_INTERVAL    = 10;
    public static final int  PREVIEW_TICKS         = 30 * 20;

    private WellBalance()
    {
    }
}
