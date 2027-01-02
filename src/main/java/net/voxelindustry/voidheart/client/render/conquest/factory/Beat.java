package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;

/** How things on a line move between two strikes of its drum, in ticks since the last. Pure and unit tested. */
final class Beat
{
    static final float PULL = 8, STRIKE = 6, LENGTH = 20;
    /** A body swings twice between beats and hangs still as the next comes, so that one runs into the other. */
    private static final float SWINGS = 2, DYING = 0.11F;
    private static final float SWING = 0.24F, SETTLE = 0.022F;

    private Beat()
    {
    }

    static float pulled(float since)
    {
        float share = Math.clamp(since / PULL, 0, 1);
        return share * share * (3 - 2 * share);
    }

    static float struck(float since)
    {
        float share = Math.clamp(since / STRIKE, 0, 1) - 1;
        return 1 + share * share * (2.2F * share + 1.2F);
    }

    /** How far a body just pulled trails the chain, in radians, each a little more or less than the next. */
    static float swing(int number, float since)
    {
        if (since <= 0 || since >= LENGTH)
            return 0;
        return SWING * (0.8F + 0.4F * noise(number, 1)) * Mth.sin(since * Mth.TWO_PI * SWINGS / LENGTH) * (float) Math.exp(-since * DYING) * (1 - since / LENGTH);
    }

    static float settle(int number, float age)
    {
        return SETTLE * Mth.sin(age * (0.045F + 0.02F * noise(number, 2)) + number * 2.4F);
    }

    /** A number from 0 to 1 that is always the same for the same two. */
    static float noise(int number, int of)
    {
        int mixed = number * 0x1F35_7A9D + of * 0x5BD1_E995;
        mixed = (mixed ^ mixed >>> 15) * 0x2C1B_3C6D;
        mixed = (mixed ^ mixed >>> 12) * 0x297A_2D39;
        return ((mixed ^ mixed >>> 15) & 0xFFFF) / 65_535F;
    }
}
