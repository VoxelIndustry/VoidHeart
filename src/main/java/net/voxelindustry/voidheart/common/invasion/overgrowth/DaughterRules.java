package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/** What it takes to cut a daughter garden down by hand, whorl by whorl, and when it snaps shut on whoever does. Pure. */
public final class DaughterRules
{
    /** How many whorls of petals lie round its eye, what each takes and what its eye does. */
    public static final int    WHORLS = 3;
    static final float         WHORL = 40, EYE = 20;
    /** How many times over a sickle's blow counts. */
    static final float         SICKLE = 2;
    /** How long it has to be left alone for a whorl to grow back, in ticks, each. */
    static final int           MENDS = 1200;

    /** How long a petal that was peeled off falls and lies, in ticks. */
    public static final int    SHEDS = 90;

    /** How long it takes to swell where its runner roots, in ticks. */
    public static final int    SWELLS = 200;

    /** How often it snaps shut, for how long it lies flat first, how long it then stays shut and when it is open again, in ticks. */
    static final int           SNAPS_EVERY = 100;
    public static final int    LIES_FLAT = 20, STAYS_SHUT = 36, OPENS_AGAIN = 56;
    /** How far from its middle it reaches and how high, in blocks, and how hard it does. */
    static final float         REACH = 2.5F, REACHES_UP = 2, SNAP = 8;
    private static final float FLATTENS = 7, SHUTS = 3;

    /** How wide and how tall it is with so many whorls left, in blocks. */
    private static final float[] ACROSS = { 0.9F, 1.4F, 1.9F, 2.4F }, TALL = { 0.95F, 1.1F, 1.25F, 1.4F };

    private DaughterRules()
    {
    }

    /**
     * What is left of one.
     *
     * @param whorls how many still lie round its eye
     * @param harm   how much the outermost of them has taken, or its eye with none left
     */
    record Body(int whorls, float harm)
    {
        static final Body WHOLE = new Body(WHORLS, 0);

        /** After a blow, which takes one whorl at most. */
        Body struck(float amount)
        {
            float harmed = harm + Math.max(0, amount);
            if (whorls == 0)
                return new Body(0, Math.min(harmed, EYE));
            return harmed >= WHORL ? new Body(whorls - 1, 0) : new Body(whorls, harmed);
        }

        boolean cut()
        {
            return whorls == 0 && harm >= EYE;
        }

        /** After so many whole spells of being left alone: what the outermost took heals, and a whorl comes back round it each time. */
        Body mended(long spells)
        {
            return spells > 0 ? new Body((int) Math.min(WHORLS, whorls + spells), 0) : this;
        }
    }

    /** Whether it strikes something so far off its middle, beside it and up from its foot, that is so wide, in blocks. */
    static boolean reaches(double beside, double up, float wide)
    {
        return beside - wide / 2 <= REACH && up <= REACHES_UP && up >= -REACHES_UP;
    }

    /** How flat its petals lie, from 0 to 1, so long after it began to snap, in ticks. */
    public static float flat(float since)
    {
        return since < 0 || since >= LIES_FLAT + SHUTS ? 0 : since < LIES_FLAT ? Mth.smoothstep(Math.min(1, since / FLATTENS)) : 1 - (since - LIES_FLAT) / SHUTS;
    }

    /** How far shut they are snapped, likewise. */
    public static float shut(float since)
    {
        if (since < LIES_FLAT || since >= OPENS_AGAIN)
            return 0;
        return since < STAYS_SHUT ? Math.min(1, (since - LIES_FLAT) / SHUTS) : 1 - Mth.smoothstep((since - STAYS_SHUT) / (OPENS_AGAIN - STAYS_SHUT));
    }

    /** How large it stands of what it comes to, so long after its runner rooted. */
    public static float swollen(float age)
    {
        return Mth.lerp(Mth.smoothstep(Math.clamp(age / SWELLS, 0, 1)), 0.18F, 1);
    }

    static float across(int whorls)
    {
        return ACROSS[Math.clamp(whorls, 0, WHORLS)];
    }

    static float tall(int whorls)
    {
        return TALL[Math.clamp(whorls, 0, WHORLS)];
    }
}
