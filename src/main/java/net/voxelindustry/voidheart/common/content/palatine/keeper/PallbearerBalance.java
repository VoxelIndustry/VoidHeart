package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Every number of a Pallbearer. All are guesses until play tunes them.
 */
public final class PallbearerBalance
{
    public static final float HEALTH = 500;
    public static final int   EXPERIENCE = 80;

    // Its shape, in blocks: how high its back is carried standing and kneeling, and the box of the body itself round that height
    public static final double STAND_HEIGHT = 13;
    public static final double KNEEL_HEIGHT = 7;
    public static final float  BODY_WIDTH   = 5;
    public static final float  BODY_HEIGHT  = 5;
    // Its hips from the middle of its body, and its feet where they rest under it, along it and to either side
    public static final double HIP_ALONG  = 8;
    public static final double HIP_ASIDE  = 2.25;
    public static final double FOOT_ALONG = 9.5;
    public static final double FOOT_ASIDE = 6.5;
    // Its legs' bones, hip to knee and knee to foot
    public static final double THIGH = 8;
    public static final double SHIN  = 15;
    // Its neck, which turns its mask: where it leaves the body along it, and its mask from there, ahead and down
    public static final double NECK_ALONG = 10.5;
    public static final double MASK_AHEAD = 4.5;
    public static final double MASK_DROP  = 4.5;
    public static final float  NECK_TURN  = 75;

    // Blocks a tick, and degrees a tick: in its procession, and after a noise
    public static final double PROCESSION_SPEED = 0.11;
    public static final double HUNT_SPEED       = 0.26;
    public static final double PROCESSION_TURN  = 0.8;
    public static final double HUNT_TURN        = 2;
    // How far its procession strays from where it was posted before it turns home
    public static final double LEASH = 112;

    // A first noise stops it to listen; another once this long has passed sets it on whoever makes it, and with none it walks on
    public static final int LISTEN_GRACE = 25;
    public static final int LISTEN_TICKS = 70;
    // How long after the last noise it gives up, and how old a noise may be for it still to strike at where it was made
    public static final int FORGET_TICKS = 180;
    public static final int FRESH_TICKS  = 50;

    // A claw: how far from its own hip it reaches, how long it hangs over its mark, how fast it falls, how long it then lies still and how long it rakes
    public static final double CLAW_REACH  = 14;
    public static final double CLAW_LIFT   = 7;
    public static final int    WINDUP_TICKS = 22;
    public static final int    SLAM_TICKS   = 3;
    public static final int    HOLD_TICKS   = 9;
    public static final int    RAKE_TICKS   = 12;
    public static final int    REST_TICKS   = 45;
    public static final int    HURT_REST_TICKS = 28;
    public static final double CLAW_RADIUS  = 2.4;
    public static final double RAKE_LENGTH  = 7;
    public static final float  CLAW_DAMAGE  = 24;
    public static final float  RAKE_DAMAGE  = 15;

    // A leg takes this much before it gives way, and only this share of a blow on one tells on the body; a blow on the mask tells more, most as it kneels
    public static final float LEG_HEALTH  = 90;
    public static final float LEG_SHARE   = 0.5F;
    public static final float MASK_SHARE  = 1.5F;
    public static final float KNEEL_MASK_SHARE = 2.5F;
    public static final int   KNEEL_TICKS = 160;
    /** How long a leg taken hold of is held. Unable to give, it takes blows whole, in its own strength as in the body's. */
    public static final int   SEIZED_TICKS = 60;

    // Its way through stone: how long it finds no way to a noise before it sinks, the sinking and the rising, and the rest between two
    public static final int    BLOCKED_TICKS = 50;
    public static final int    SINK_TICKS    = 30;
    public static final int    RISE_TICKS    = 40;
    public static final int    SINK_REST     = 400;
    public static final double SINK_REACH    = 64;

    // The pall under its back: how far either side of its middle it smothers
    public static final double PALL_ALONG = 8;
    public static final double PALL_ASIDE = 4;

    private PallbearerBalance()
    {
    }
}
