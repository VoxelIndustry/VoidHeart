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

    public static final double HEALTH = 1000;
    /** Its bite, before armour: an unarmoured player dies of one. */
    public static final double BITE_DAMAGE = 50;
    public static final float  CAR_DAMAGE  = 8;
    /** A sprinting player covers 5.612 blocks a second; it runs at nine tenths of that. */
    public static final double SPRINT_PER_TICK = 5.612 / SECOND;
    public static final double SPEED = SPRINT_PER_TICK * 0.9;
    /** How far its head turns in a tick, so a U-turn takes it about two and a half seconds. */
    public static final float  TURN_DEGREES = 3.6F;
    /** Half its head's width, which it keeps from the tunnel's walls. */
    public static final double HEAD_HALF = 2;
    public static final float  WIDTH = 4;
    public static final float  HEIGHT = 4;
    /** The head and its cars, each this long, the cars following where the head went. */
    public static final int    SEGMENTS = 4;
    public static final double SEGMENT_LENGTH = (double) BODY_LENGTH / SEGMENTS;
    /** How far past its snout its bite reaches. */
    public static final double BITE_REACH = 2;
    public static final int    BITE_EVERY = 30;
    /** How far from a Contravoid field's edge its head stops, so its bite never reaches in. */
    public static final double WALL_MARGIN = SEGMENT_LENGTH / 2 + BITE_REACH;
    public static final int    CAR_EVERY  = 10;
    public static final double CAR_SHOVE  = 0.6;
    /** How long the darkness it brings lasts on a player, renewed while it stands. */
    public static final int    DARKNESS_TICKS   = 3 * SECOND;
    public static final int    DARKNESS_RENEW   = SECOND;
    /** How loud each whistle is: the far one barely heard. */
    public static final float  FAR_VOLUME   = 0.35F;
    public static final float  NEAR_VOLUME  = 0.7F;
    public static final float  CLOSE_VOLUME = 1.2F;

    private ConvoyBalance()
    {
    }
}
