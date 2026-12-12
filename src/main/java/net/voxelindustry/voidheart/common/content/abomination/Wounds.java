package net.voxelindustry.voidheart.common.content.abomination;

/** How torn a creature's hide shows, from 0 whole to {@link #DEEPEST}, and which of its rents a Metal body has had plated over with lead. */
public final class Wounds
{
    public static final int DEEPEST = 3;

    private Wounds()
    {
    }

    public static int stage(float health, float maxHealth)
    {
        if (maxHealth <= 0)
            return 0;
        float share = health / maxHealth;
        int stage = 0;
        for (float threshold : AbominationBalance.WOUND_STAGES)
            if (share < threshold)
                stage++;
        return Math.min(stage, DEEPEST);
    }

    /** The deepest stage plated over once a nugget is laid on a body at this health, kept for good. */
    public static int patchedAfter(int patched, float healthBefore, float maxHealth)
    {
        return Math.max(patched, stage(healthBefore, maxHealth));
    }
}
