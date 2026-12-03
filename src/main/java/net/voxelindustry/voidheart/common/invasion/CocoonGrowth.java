package net.voxelindustry.voidheart.common.invasion;

/**
 * How a cocoon grows, what it holds, and what wakes it. It ripens over {@link InvasionBalance#COCOON_GROW_TICKS}, swelling and toughening as it goes;
 * from {@link InvasionBalance#COCOON_HATCHABLE} it holds a shoggoth as strong as it is grown. Player noise builds up in it as vibrations it hears and
 * fades again, and once enough has built up a cocoon that holds a shoggoth breaks; a younger one sleeps on whatever it hears. Pure, so it is unit tested.
 */
public final class CocoonGrowth
{
    private CocoonGrowth()
    {
    }

    public static float growth(float growth, int ticks)
    {
        return Math.min(1, growth + ticks / (float) InvasionBalance.COCOON_GROW_TICKS);
    }

    public static boolean holdsShoggoth(float growth)
    {
        return growth >= InvasionBalance.COCOON_HATCHABLE;
    }

    public static boolean isRipe(float growth)
    {
        return growth >= 1;
    }

    public static float maxHealth(float growth)
    {
        return InvasionBalance.COCOON_HEALTH_YOUNG + (InvasionBalance.COCOON_HEALTH_RIPE - InvasionBalance.COCOON_HEALTH_YOUNG) * clamp(growth);
    }

    public static float scale(float growth)
    {
        return InvasionBalance.COCOON_SCALE_YOUNG + (InvasionBalance.COCOON_SCALE_RIPE - InvasionBalance.COCOON_SCALE_YOUNG) * clamp(growth);
    }

    /**
     * The share of its full health the shoggoth comes out with, or 0 if the cocoon is too young to hold one.
     */
    public static float shoggothShare(float growth)
    {
        return holdsShoggoth(growth) ? clamp(growth) : 0;
    }

    /**
     * What a vibration of this frequency, from 1 for a footstep to 15, adds to the noise it has heard.
     */
    public static float noiseOf(int frequency)
    {
        return InvasionBalance.COCOON_NOISE_BASE + InvasionBalance.COCOON_NOISE_PER * Math.max(0, frequency);
    }

    /**
     * Noise after this many quiet ticks.
     */
    public static float calmed(float noise, int ticks)
    {
        return Math.max(0, noise - InvasionBalance.COCOON_CALM * ticks);
    }

    /**
     * Whether this much noise breaks a cocoon this grown.
     */
    public static boolean wakes(float noise, float growth)
    {
        return holdsShoggoth(growth) && noise >= InvasionBalance.COCOON_WAKE;
    }

    private static float clamp(float growth)
    {
        return Math.max(0, Math.min(1, growth));
    }
}
