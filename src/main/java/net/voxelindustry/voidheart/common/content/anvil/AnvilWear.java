package net.voxelindustry.voidheart.common.content.anvil;

/**
 * How well a sin metal anvil shrugs off the wear vanilla deals an anvil, on use and on a hard landing. Vanilla rolls whether a blow wears an anvil a
 * stage; a sin metal anvil then rolls again and keeps its stage on a roll under its resilience, so it lasts {@code 1 / (1 - resilience)} times as long.
 */
public final class AnvilWear
{
    /** Arrogant iron anvils last twice as long as an iron one. */
    public static final float ARROGANT_IRON_RESILIENCE = 0.5F;
    /** Seething steel anvils last four times as long as an iron one. */
    public static final float SEETHING_STEEL_RESILIENCE = 0.75F;

    private AnvilWear()
    {
    }

    /** Whether a blow vanilla says wears the anvil does, given a roll in [0, 1). */
    public static boolean wears(float resilience, float roll)
    {
        return roll >= resilience;
    }

    /** How many times longer than an iron anvil one of this resilience lasts. */
    public static float lifetimeFactor(float resilience)
    {
        return 1F / (1F - resilience);
    }
}
