package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.util.Mth;

/** How the hands the Handmaiden's Mask calls out of the stone come, close, hold and let go. Pure and unit tested. */
public final class WallHands
{
    /** How far past a foe's side a wall may stand. */
    public static final double REACH = 2.5;
    /** How long they take to come and to close, how long they hold once closed, and how long they take to draw back, in ticks. */
    public static final int    COMES = 4, CLOSES = 3, HOLDS = 50, DRAWS = 8;
    /** How long after letting go the stone leaves a foe alone, and how many foes it holds for one wearer at once. */
    public static final int    RESTS = 160;
    public static final int    MOST  = 3;
    /** How fast they draw a foe to the wall, in blocks a tick. */
    public static final double DRAG  = 0.3;

    private WallHands()
    {
    }

    /** From 0 in the stone to 1 on their foe. */
    public static float out(float age, float loose)
    {
        float come = ease(age / COMES);
        return loose <= 0 ? come : come * (1 - ease((loose - DRAWS * 0.25F) / (DRAWS * 0.75F)));
    }

    /** From 0 open to 1 closed. */
    public static float grip(float age, float loose)
    {
        float close = ease((age - COMES) / CLOSES);
        return loose <= 0 ? close : close * (1 - ease(loose / (DRAWS * 0.35F)));
    }

    /** Whether they have their foe, at an age in ticks. */
    public static boolean has(int age)
    {
        return age >= COMES;
    }

    public static boolean done(int age)
    {
        return age >= COMES + CLOSES + HOLDS;
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
