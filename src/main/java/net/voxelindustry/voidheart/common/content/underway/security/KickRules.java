package net.voxelindustry.voidheart.common.content.underway.security;

import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;

/** How many kicks a wall takes and how a kick looks. Pure. */
public final class KickRules
{
    private KickRules()
    {
    }

    /** @return how many kicks bring down a block: one for wood and stone, more the harder it is, never more than {@link SecurityBalance#KICKS_MOST} */
    public static int kicks(float hardness)
    {
        return Math.clamp((int) Math.ceil(hardness / SecurityBalance.KICK_BREAKS), 1, SecurityBalance.KICKS_MOST);
    }

    /** @return how far a block has cracked after some of the kicks it takes, from 0 to 9 as a mined block's cracks run */
    public static int cracks(int kicked, int needed)
    {
        return Math.clamp(10L * kicked / needed - 1, 0, 9);
    }

    /**
     * @param progress how far through its kick a machine is, from 0 to 1, the foot landing at {@link SecurityBalance#KICK_WIND_TICKS}
     * @return how far its leg swings, from -1 drawn back through 0 at rest to 1 straight out in front
     */
    public static float swing(float progress)
    {
        float lands = SecurityBalance.KICK_WIND_TICKS / (float) SecurityBalance.KICK_TICKS;
        if (progress <= 0 || progress >= 1)
            return 0;
        float drawn = lands * 0.75F;
        if (progress < drawn)
            return -smooth(progress / drawn);
        if (progress < lands)
            return -1 + 2 * (progress - drawn) / (lands - drawn);
        return 1 - smooth((progress - lands) / (1 - lands));
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
