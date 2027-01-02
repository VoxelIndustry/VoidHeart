package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.util.Mth;

/**
 * How a full squad leaves, in ticks from the moment its skull is finished: the hood comes off, its eyes light, it lifts, and the ranks stamp, present arms and
 * turn to the way out before the head steps off.
 */
public final class Departure
{
    public static final int HOOD = 16, EYES = 30, RISEN = 44, STAMP = 46, PRESENT = 50, ORDER = 72, TURN = 76, MARCH = 100;
    private static final int ROLL = 5, STAMPING = 4;

    private Departure()
    {
    }

    public static float bared(float age)
    {
        return eased(age / HOOD);
    }

    public static float risen(float age)
    {
        return eased((age - HOOD) / (RISEN - HOOD));
    }

    public static float out(float age)
    {
        return eased((age - RISEN) / (MARCH - RISEN));
    }

    /** How far it has turned about, if they leave past their perch. */
    public static float about(float age)
    {
        return eased((age - ORDER) / (MARCH - ORDER));
    }

    public static boolean lit(int age)
    {
        return age >= HOOD;
    }

    public static boolean presents(int age)
    {
        return age >= PRESENT && age < ORDER;
    }

    public static boolean stamps(int age)
    {
        return age >= RISEN - STAMPING && age < STAMP;
    }

    public static boolean turned(int age)
    {
        return age >= TURN;
    }

    public static boolean beats(int age)
    {
        return age < STAMP ? age % ROLL == 0 : age == STAMP || age == ORDER || age == MARCH;
    }

    private static float eased(float share)
    {
        return Mth.smoothstep(Math.clamp(share, 0, 1));
    }
}
