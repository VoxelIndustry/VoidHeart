package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.curse.CurseTimings;

/**
 * When each change of the tithe comes, in ticks since it struck. At the end it snaps back to the bearer's own outline before it fades.
 */
public final class TitheTimeline
{
    public static final int DURATION = CurseTimings.TITHE_TICKS;

    public static final int PRESENCE_STEPS = 3;
    public static final int APPEAR_TICKS   = 18;
    public static final int FADE_TICKS     = 18;

    public static final int STRETCH_START = 100;
    public static final int STRETCH_END   = 300;

    public static final int GROWTH_START  = 300;
    public static final int GROWTH_END    = 700;
    public static final int HORN_PIXELS   = 10;
    public static final int CLAW_PIXELS   = 5;

    public static final int LAG_TICKS     = 5;

    public static final int EYES_OPEN     = 700;
    public static final int BLINK_EVERY   = 70;
    public static final int BLINK_TICKS   = 3;

    public static final int GRIN_START    = 800;
    public static final int GRIN_END      = 1000;
    // Head pixels each side of the middle, one past the head's own four
    public static final int GRIN_PIXELS   = 5;

    public static final int REACH_START   = 1100;
    public static final int SNAP          = 1700;

    private TitheTimeline()
    {
    }

    public static float presence(float age)
    {
        float in = Math.min(1, (age + 1) / APPEAR_TICKS);
        float out = Math.min(1, (DURATION - age) / FADE_TICKS);
        float level = Math.max(0, Math.min(in, out));
        return (float) Math.ceil(level * PRESENCE_STEPS) / PRESENCE_STEPS;
    }

    public static boolean snapped(float age)
    {
        return age >= SNAP;
    }

    public static float stretch(float age)
    {
        if (snapped(age))
            return 0;
        float t = Mth.clamp((age - STRETCH_START) / (STRETCH_END - STRETCH_START), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static int hornPixels(float age)
    {
        return snapped(age) ? 0 : grown(age, HORN_PIXELS);
    }

    public static int clawPixels(float age)
    {
        return snapped(age) ? 0 : grown(age, CLAW_PIXELS);
    }

    public static float growth(float age)
    {
        return snapped(age) ? 0 : Mth.clamp((age - GROWTH_START) / (GROWTH_END - GROWTH_START), 0, 1);
    }

    private static int grown(float age, int pixels)
    {
        return Math.min(pixels, (int) Math.floor(growth(age) * (pixels + 0.999F)));
    }

    public static int lag(float age)
    {
        return age >= GROWTH_START && !snapped(age) ? LAG_TICKS : 0;
    }

    // Blinks once in each stretch of BLINK_EVERY ticks, when the seed says
    public static boolean eyesOpen(int age, long seed)
    {
        if (age < EYES_OPEN || snapped(age))
            return false;
        int period = (age - EYES_OPEN) / BLINK_EVERY;
        if (period == 0)
            return true;
        long mixed = (seed ^ (period * 0x9E3779B97F4A7C15L)) * 0xBF58476D1CE4E5B9L;
        int blinkAt = (int) Math.floorMod(mixed >>> 17, (long) (BLINK_EVERY - BLINK_TICKS));
        int within = (age - EYES_OPEN) % BLINK_EVERY;
        return within < blinkAt || within >= blinkAt + BLINK_TICKS;
    }

    public static int grinPixels(float age)
    {
        if (snapped(age))
            return 0;
        float t = Mth.clamp((age - GRIN_START) / (GRIN_END - GRIN_START), 0, 1);
        if (t <= 0)
            return 0;
        return Math.min(GRIN_PIXELS, 1 + (int) Math.floor(t * (GRIN_PIXELS - 0.001F)));
    }

    public static boolean reaching(float age)
    {
        return age >= REACH_START && !snapped(age);
    }
}
