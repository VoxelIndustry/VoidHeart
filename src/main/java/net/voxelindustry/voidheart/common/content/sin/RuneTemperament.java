package net.voxelindustry.voidheart.common.content.sin;

import net.voxelindustry.voidheart.common.content.rune.Glyph;

import static net.voxelindustry.voidheart.common.content.sin.SinBalance.*;

/**
 * What a sin does to the rune on its weapon at a devotion, from 0 for a novice to 1 for a devoted wielder. Each sin carries its bonus and its malus into the
 * rune, so a devoted wielder gets more from it and pays more for it, and each is strongest with its kindred element. Pure, as {@link SinTemperament} is.
 */
public final class RuneTemperament
{
    private RuneTemperament()
    {
    }

    /**
     * The element a sin is kindred to: Wrath's Fiery burns longer, Sloth's Stillness holds longer, Gluttony's Suffering feeds its wielder, Greed's Contravoid
     * hands its wielder what it strips, and Pride's Void folds longer and pulls harder.
     */
    public static Glyph kindred(Sin sin)
    {
        return switch (sin)
        {
            case PRIDE -> Glyph.VOID;
            case WRATH -> Glyph.FIERY;
            case GLUTTONY -> Glyph.SUFFERING;
            case SLOTH -> Glyph.STILLNESS;
            case GREED -> Glyph.CONTRAVOID;
        };
    }

    // Pride

    /**
     * How strongly a pride rune answers after this many answers in a row without its wielder being hurt. The streak is capped like the blade's own stacks.
     */
    public static float prideStrength(int streak, float devotion)
    {
        int stacks = Math.clamp(streak, 0, SinTemperament.prideMaxStacks(devotion));
        return 1 + stacks * lerp(PRIDE_RUNE_STACK_NOVICE, PRIDE_RUNE_STACK_DEVOTED, devotion);
    }

    /**
     * Ticks a pride rune falters after its wielder is struck, or 0 before they are devoted enough for it to.
     */
    public static int prideFalterTicks(float devotion)
    {
        if (devotion < PRIDE_RUNE_FALTER_FROM)
            return 0;
        return lerp(PRIDE_RUNE_FALTER_NOVICE, PRIDE_RUNE_FALTER_DEVOTED, (devotion - PRIDE_RUNE_FALTER_FROM) / (1 - PRIDE_RUNE_FALTER_FROM));
    }

    /**
     * How much longer a Void rune's folds hold, and how much harder it pulls, on a pride blade.
     */
    public static float prideKindredFold(float devotion)
    {
        return 1 + lerp(PRIDE_KINDRED_FOLD_NOVICE, PRIDE_KINDRED_FOLD_DEVOTED, devotion);
    }

    // Wrath

    /**
     * A wrath rune answers harder the lower its wielder's health, as the blade does.
     */
    public static float wrathStrength(float health, float maxHealth, float devotion)
    {
        return SinTemperament.wrathMultiplier(health, maxHealth, devotion);
    }

    /**
     * The share of the healing a wrath blade's runes give, to anyone, that is kept: rage mends nothing.
     */
    public static float wrathMending(float devotion)
    {
        return 1 - lerp(WRATH_HEAL_CUT_NOVICE, WRATH_HEAL_CUT_DEVOTED, devotion);
    }

    /**
     * How much longer a Fiery rune burns on a wrath blade.
     */
    public static float wrathKindredBurn(float devotion)
    {
        return 1 + lerp(WRATH_KINDRED_BURN_NOVICE, WRATH_KINDRED_BURN_DEVOTED, devotion);
    }

    // Gluttony

    /**
     * Food an empty gluttony rune eats from its wielder to answer anyway.
     */
    public static float gluttonyFood(float devotion)
    {
        return lerp(GLUTTONY_RUNE_FOOD_NOVICE, GLUTTONY_RUNE_FOOD_DEVOTED, devotion);
    }

    /**
     * Food a gluttony wielder gains for each point of harm their Suffering rune does.
     */
    public static float gluttonyKindredFeed(float devotion)
    {
        return lerp(GLUTTONY_KINDRED_FEED_NOVICE, GLUTTONY_KINDRED_FEED_DEVOTED, devotion);
    }

    // Sloth

    /**
     * Charge a sloth rune gains for each second its wielder stands still.
     */
    public static int slothRefill(float devotion)
    {
        return lerp(SLOTH_RUNE_REFILL_NOVICE, SLOTH_RUNE_REFILL_DEVOTED, devotion);
    }

    /**
     * The cost of a sloth rune's answer, raised while its wielder sprints.
     */
    public static int slothCost(int cost, boolean sprinting, float devotion)
    {
        if (!sprinting)
            return cost;
        return Math.round(cost * (1 + lerp(SLOTH_RUNE_SPRINT_COST_NOVICE, SLOTH_RUNE_SPRINT_COST_DEVOTED, devotion)));
    }

    /**
     * How much longer a Stillness rune holds on a sloth blade.
     */
    public static float slothKindredHold(float devotion)
    {
        return 1 + lerp(SLOTH_KINDRED_HOLD_NOVICE, SLOTH_KINDRED_HOLD_DEVOTED, devotion);
    }

    // Greed

    /**
     * Ticks an empty greed rune waits between answers on credit.
     */
    public static int greedCreditCooldown(float devotion)
    {
        return lerp(GREED_RUNE_CREDIT_COOLDOWN_NOVICE, GREED_RUNE_CREDIT_COOLDOWN_DEVOTED, devotion);
    }

    /**
     * Ticks of weakness each answer on credit adds to the wielder's debt.
     */
    public static int greedDebtTicks(float devotion)
    {
        return lerp(GREED_RUNE_DEBT_TICKS_NOVICE, GREED_RUNE_DEBT_TICKS_DEVOTED, devotion);
    }

    /**
     * The share of each effect a Contravoid rune strips that goes to a greed wielder, for that share of the time it had left.
     */
    public static float greedKindredSeize(float devotion)
    {
        return lerp(GREED_KINDRED_SEIZE_NOVICE, GREED_KINDRED_SEIZE_DEVOTED, devotion);
    }
}
