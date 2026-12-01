package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.RandomSource;

/**
 * When the tithe chews on whatever its hand holds: bursts of a few bites, a swallow, then a pause, for as long as the hand stays on it.
 */
public final class TitheRhythm
{
    public enum Beat
    {
        NONE,
        CHEW,
        SWALLOW
    }

    public static final int BITE_GAP_MIN     = 4;
    public static final int BITE_GAP_MORE    = 3;
    public static final int BITES_MIN        = 3;
    public static final int BITES_MORE       = 3;
    public static final int SWALLOW_AFTER    = 5;
    public static final int PAUSE_MIN        = 14;
    public static final int PAUSE_MORE       = 16;

    private int wait;
    private int bitesLeft;
    private boolean swallowDue;

    public Beat tick(boolean touching, RandomSource random)
    {
        if (!touching)
        {
            wait = 0;
            bitesLeft = 0;
            swallowDue = false;
            return Beat.NONE;
        }
        if (wait > 0)
        {
            wait--;
            return Beat.NONE;
        }
        if (swallowDue)
        {
            swallowDue = false;
            wait = PAUSE_MIN + random.nextInt(PAUSE_MORE + 1);
            return Beat.SWALLOW;
        }

        if (bitesLeft == 0)
            bitesLeft = BITES_MIN + random.nextInt(BITES_MORE + 1);
        bitesLeft--;
        if (bitesLeft == 0)
        {
            swallowDue = true;
            wait = SWALLOW_AFTER;
        }
        else
            wait = BITE_GAP_MIN + random.nextInt(BITE_GAP_MORE + 1);
        return Beat.CHEW;
    }
}
