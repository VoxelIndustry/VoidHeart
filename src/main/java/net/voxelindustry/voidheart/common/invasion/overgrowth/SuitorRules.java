package net.voxelindustry.voidheart.common.invasion.overgrowth;

import java.util.List;

/** When an overgrowth sends its Suitors out and after what, and what becomes of what they bring. Pure. */
final class SuitorRules
{
    /** What a Suitor goes out for: a creature of a kind not taken yet, a plant of one, or one more of a kind that makes Changelings. */
    enum Quarry
    {
        KIND, PLANT, MORE
    }

    /** How often one goes out, how long after opening the first does, and how soon another looks where the last found nothing, in ticks. */
    static final int   EVERY = 4800, FIRST = 1200, AGAIN = 1200;
    /** How far past its Verdure one looks, in blocks. */
    static final int   PAST = 32;
    /** One trip in so many is for a plant. */
    static final int   PLANTS_ODDS = 3;
    static final float HEALTH = 8;

    /** How long it dusts a creature and a plant, in ticks. */
    static final int   DUSTS = 60;
    /** How long a pod takes to shut, and how long its sleeper then lies before a strain walks it off, in ticks. */
    static final int   SHUTS = 200, HATCHES = 6000;
    /** How many blows open one. */
    static final int   BLOWS = 3;

    private SuitorRules()
    {
    }

    /** How long it is sated with a new kind it was brought before one goes out for the next, in ticks. Those after more of a kind it has go on meanwhile. */
    static int sated(OvergrowthStage stage)
    {
        return switch (stage)
        {
            case BLOOM -> 6000;
            case NURSERY -> 8400;
            case ORCHARD -> 3600;
            case CHOIR, EDEN -> 24000;
        };
    }

    /** How many are out at once. */
    static int out(OvergrowthStage stage)
    {
        return switch (stage)
        {
            case BLOOM, NURSERY -> 1;
            case ORCHARD -> 2;
            case CHOIR, EDEN -> 3;
        };
    }

    /** How many Changelings an overgrowth keeps. */
    static int changelings(OvergrowthStage stage)
    {
        return switch (stage)
        {
            case BLOOM -> 0;
            case NURSERY -> 4;
            case ORCHARD -> 8;
            case CHOIR -> 12;
            case EDEN -> 16;
        };
    }

    /**
     * What to look for, the next where there is none of the last.
     *
     * @param roll below {@link #PLANTS_ODDS}, evenly
     * @param sated whether it is still sated with the last kind, or about to be brought one
     * @param kept  how many Changelings it has, those still in their pods and being led there included
     */
    static List<Quarry> looks(OvergrowthStage stage, int roll, boolean sated, int kept)
    {
        boolean more = kept < changelings(stage);
        if (sated)
            return more ? List.of(Quarry.MORE) : List.of();
        if (roll == 0)
            return more ? List.of(Quarry.PLANT, Quarry.KIND, Quarry.MORE) : List.of(Quarry.PLANT, Quarry.KIND);
        return more ? List.of(Quarry.KIND, Quarry.MORE, Quarry.PLANT) : List.of(Quarry.KIND, Quarry.PLANT);
    }

    /** Whether a sleeper of a kind a strain can walk is walked off now. */
    static boolean hatches(OvergrowthStage stage, int slept, int kept)
    {
        return slept >= HATCHES && kept < changelings(stage);
    }
}
