package net.voxelindustry.voidheart.common.content.rune;

/**
 * How a sin colours the rune on its weapon as it answers: how strongly it acts, and how much longer a Fiery rune burns and a Stillness rune holds.
 */
public record RuneColour(float strength, float burn, float hold)
{
    public static final RuneColour PLAIN = new RuneColour(1, 1, 1);

    public float burnSeconds(float seconds)
    {
        return seconds * strength * burn;
    }

    public int holdTicks(int ticks)
    {
        return Math.round(ticks * strength * hold);
    }

    public float damage(float damage)
    {
        return damage * strength;
    }
}
