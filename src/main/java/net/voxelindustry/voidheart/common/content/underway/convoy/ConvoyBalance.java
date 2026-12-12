package net.voxelindustry.voidheart.common.content.underway.convoy;

/** Every number of the Armored Convoy, in ticks and blocks. */
public final class ConvoyBalance
{
    private static final int SECOND = 20;

    /** The whistles heard while the clock runs, counted from the first player in. */
    public static final int WHISTLE_FAR   = 25 * SECOND;
    public static final int WHISTLE_NEAR  = 45 * SECOND;
    public static final int WHISTLE_CLOSE = 55 * SECOND;
    /** When darkness falls and the convoy forms, if a place is free for it. */
    public static final int FORM_AT       = 60 * SECOND;
    /** With no place free the clock goes back this far each time it would form, so the near and close whistles sound again now and then. */
    public static final int HELD_BACK     = 20 * SECOND;
    public static final int DARKENING     = 2 * SECOND;
    public static final int ASSEMBLING    = 8 * SECOND;
    /** How long a formed convoy waits with nobody in its haunt before it comes apart. */
    public static final int LEAVE_GRACE   = 3 * SECOND;
    public static final int COMING_APART  = 4 * SECOND;
    /** A haunt remembers this long that it was entered or that its convoy left, so stepping out doesn't start the minute over. */
    public static final int MEMORY        = 2 * 60 * SECOND;
    /** Where the clock starts in a haunt its convoy left within {@link #MEMORY}. */
    public static final int REENTRY_START = 30 * SECOND;

    /** How long the convoy's body is, head to tail, and so the free stretch it needs to form. */
    public static final int BODY_LENGTH  = 18;
    /** How far from the nearest player it would rather form. */
    public static final int FORM_NEAREST = 30;
    public static final int FORM_FARTHEST = 45;
    /** It never forms nearer than this to a player. */
    public static final int FORM_LEAST   = 16;

    private ConvoyBalance()
    {
    }
}
