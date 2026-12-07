package net.voxelindustry.voidheart.common.content.rune;

/**
 * How a sin colours the rune on its weapon as it answers: how strongly it acts, and what its kindred element gains. A Fiery rune burns longer and a Stillness
 * rune holds longer; a Suffering rune feeds its wielder for each point of harm; a Contravoid rune hands its wielder a share of what it strips; a Void rune folds
 * longer and pulls harder.
 *
 * @param feed  food its wielder gains for each point of harm
 * @param seize the share of the time left on each stripped effect its wielder takes
 * @param fold  how much longer folds hold and how much harder pulls draw
 * @param mend  the share of the healing its runes give that is kept: wrath cuts it
 */
public record RuneColour(float strength, float burn, float hold, float feed, float seize, float fold, float mend)
{
    public static final RuneColour PLAIN = new RuneColour(1, 1, 1);

    public RuneColour(float strength, float burn, float hold)
    {
        this(strength, burn, hold, 0, 0, 1, 1);
    }

    public static RuneColour feeding(float feed)
    {
        return new RuneColour(1, 1, 1, feed, 0, 1, 1);
    }

    public static RuneColour seizing(float seize)
    {
        return new RuneColour(1, 1, 1, 0, seize, 1, 1);
    }

    /**
     * The same colour, acting this much more strongly.
     */
    public RuneColour strengthened(float factor)
    {
        return new RuneColour(strength * factor, burn, hold, feed, seize, fold, mend);
    }

    public RuneColour folding(float fold)
    {
        return new RuneColour(strength, burn, hold, feed, seize, fold, mend);
    }

    /** The same colour, its runes' healing cut to this share. */
    public RuneColour mending(float mend)
    {
        return new RuneColour(strength, burn, hold, feed, seize, fold, mend);
    }

    /** What a rune of this colour heals: never strengthened by the sin, only cut by it. */
    public float heal(float amount)
    {
        return amount * mend;
    }

    public float burnSeconds(float seconds)
    {
        return seconds * strength * burn;
    }

    public int holdTicks(int ticks)
    {
        return Math.round(ticks * strength * hold);
    }

    public int foldTicks(int ticks)
    {
        return Math.round(ticks * fold);
    }

    public float damage(float damage)
    {
        return damage * strength;
    }
}
