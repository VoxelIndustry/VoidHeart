package net.voxelindustry.voidheart.client.body.unfinished;

import net.minecraft.util.Mth;

/** How organs come out, wither and stir, pure: every share goes from 0 to 1, every age is in ticks. */
public final class OrganMotion
{
    /** How much of its own turn each bone's coming out laps over the next one's. */
    private static final float LAPS = 0.6F;
    private static final float FALLS = 0.012F;
    private static final int   GLANCES_EVERY = 46, BLINKS_EVERY = 97, SHUT_FOR = 4, TWITCHES_EVERY = 130, TWITCHES_FOR = 8;
    private static final float TWITCH = 0.28F, BRISTLES = 0.5F, LIES_FLAT = 0.16F, FOLDED = 0.75F, SWAYS = 0.06F, SWAY_PACE = 0.11F;
    private static final float DROOPS = 0.28F;

    private OrganMotion()
    {
    }

    /** How far out the bones of a turn are once the whole organ is out by a share. */
    public static float out(int stage, int stages, float share)
    {
        float turn = share * (stages + 1 + LAPS) - stage;
        return ease(turn / (1 + LAPS));
    }

    private static float ease(float share)
    {
        float left = 1 - Math.clamp(share, 0, 1);
        return 1 - left * left;
    }

    public static float fallen(float since)
    {
        return FALLS * since * since;
    }

    public static float droop(float withered)
    {
        return DROOPS * withered * withered;
    }

    /** Which way an eye glances: 0 or 1. Now and then they all look the same way. */
    public static int glance(int seed, float age)
    {
        long turn = (long) (age / GLANCES_EVERY);
        int together = Math.floorMod(scatter(turn, 0), 3);
        return together < 2 ? together : Math.floorMod(scatter(turn, seed), 2);
    }

    public static boolean shut(int seed, float age)
    {
        int every = BLINKS_EVERY + seed * 11;
        return (age + seed * 31) % every < SHUT_FOR;
    }

    public static float twitch(int seed, float age)
    {
        float into = (age + (seed > 0 ? 50 : 0)) % TWITCHES_EVERY;
        return into < TWITCHES_FOR ? TWITCH * Mth.sin(into / TWITCHES_FOR * Mth.PI) : 0;
    }

    /** How a quill leans from where it lies, in radians: further out the more its bearer is hurt. */
    public static float bristle(float hurt)
    {
        return LIES_FLAT - BRISTLES * Math.clamp(hurt, 0, 1);
    }

    /** How much of its angle a sail stands out at. */
    public static float spread(int seed, float open, float age)
    {
        return Mth.lerp(Math.clamp(open, 0, 1), FOLDED, 1) + SWAYS * Mth.sin(age * SWAY_PACE + seed * 1.7F);
    }

    private static int scatter(long turn, int seed)
    {
        long mixed = (turn * 31 + seed) * 0x9E3779B97F4A7C15L;
        return (int) (mixed >>> 40);
    }
}
