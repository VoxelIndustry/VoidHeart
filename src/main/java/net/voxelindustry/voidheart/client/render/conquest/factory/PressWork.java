package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;

/** How the press's front leaf heaves up, slams shut and falls open, and its rear die rams on it beat after beat in between. Pure and unit tested. */
final class PressWork
{
    static final int   HEAVE = 1, SLAM = 2, PART = 28, FALL = 29;
    /** How many ticks after its beat the slam lands, and a ram drives home at the earliest. */
    static final float SLAMMED = 4, RAM = 3;
    private static final float HEAVES = 13, PARTS = 11, FALLS = 7, HALF = 0.52F, KICK = 0.13F, BOUNCE = 0.05F;

    private PressWork()
    {
    }

    /** How far open the front leaf lies, from 0 shut to 1 flat in its pit. */
    static float leaf(int beat, float since)
    {
        return switch (beat)
        {
            case HEAVE -> Mth.lerp(eased(since / HEAVES), 1, HALF);
            case SLAM -> HALF * (1 - squared(since / SLAMMED));
            case FALL -> since < FALLS ? squared(since / FALLS) : 1 - bounce((since - FALLS) / FALLS);
            default -> beat > SLAM && beat < FALL ? 0 : 1;
        };
    }

    /** How far the rear die is driven in, from 0 back on its braces to 1 shut. */
    static float ram(int number, int beat, float since)
    {
        if (beat < SLAM || beat > PART)
            return 0;
        if (beat == SLAM)
            return squared((since - 1) / SLAMMED);
        if (beat == PART)
            return 1 - eased(since / PARTS);
        float home = home(number, beat);
        return since < home ? 1 - KICK * eased(since / (home - 1)) : 1 - KICK * (1 - squared(since - home));
    }

    static int home(int number, int beat)
    {
        return (int) (RAM + 4 * Beat.noise(number, 300 + beat));
    }

    /** Whether there is a body between them to be seen. */
    static boolean pressed(int beat)
    {
        return beat >= PART;
    }

    /** How far the leaf leans out from standing shut, in radians, and how much of the way its foot has slid out from under it. It leans before it slides. */
    static float lean(float open)
    {
        return Mth.HALF_PI * eased(open * 1.15F);
    }

    static float slid(float open)
    {
        return eased((open - 0.3F) / 0.7F);
    }

    static float eased(float share)
    {
        float clamped = Math.clamp(share, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    private static float squared(float share)
    {
        float clamped = Math.clamp(share, 0, 1);
        return clamped * clamped;
    }

    private static float bounce(float share)
    {
        return share >= 1 ? 0 : BOUNCE * Mth.sin(share * Mth.PI);
    }
}
