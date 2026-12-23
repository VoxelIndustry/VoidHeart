package net.voxelindustry.voidheart.common.content.palatine.mask;

/** When a wearer of the Nightjar's Mask stoops, and what going through a foe does to it. Speeds are in blocks a tick. Pure and unit tested. */
public final class MaskStoop
{
    /** How fast a fall must be, one of about three blocks, and how fast a glide, whichever way it goes. */
    public static final double FALLING = 0.62, GLIDING = 0.75;
    /** Past this in a tick they were carried, not falling. */
    public static final double CARRIED = 8;
    /** What the slowest stoop does to a foe, how much more for each block a tick past it, and the most. */
    public static final float  LEAST = 8, PER_SPEED = 11, MOST = 36;
    /** How far to either side of them a foe is still in their way. */
    public static final double WIDE = 0.7;
    /** How long a fall is forgiven after going through a foe, in ticks. */
    public static final int    FORGIVEN = 10;
    /** How long what flies is kept down once knocked out of the air, how fast it is driven down, and how high off the ground it counts as flying. */
    public static final int    GROUNDED = 80;
    public static final double DRIVEN = 0.9;
    public static final double ALOFT = 1.5;

    private MaskStoop()
    {
    }

    public static boolean stoops(double east, double up, double south, boolean gliding, boolean standing)
    {
        double speed = speed(east, up, south);
        return !standing && speed <= CARRIED && (-up >= FALLING || gliding && speed >= GLIDING);
    }

    public static double speed(double east, double up, double south)
    {
        return Math.sqrt(east * east + up * up + south * south);
    }

    public static float damage(double speed)
    {
        return Math.min(MOST, LEAST + PER_SPEED * (float) Math.max(0, speed - FALLING));
    }
}
