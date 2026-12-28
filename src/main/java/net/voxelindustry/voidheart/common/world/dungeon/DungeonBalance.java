package net.voxelindustry.voidheart.common.world.dungeon;

/**
 * The numbers behind dungeon parties and elites.
 */
public final class DungeonBalance
{
    /** How many mobs a dungeon holds against its base count, before any newcomer's reinforcements. */
    public static final double POPULATION = 1.5;

    /** The share of a dungeon's mobs that are elites, by difficulty from 1 to 5. */
    public static final double[] ELITE_SHARE = { 0, 0.05, 0.08, 0.12, 0.18 };
    public static final double ELITE_HEALTH = 2;
    public static final double ELITE_DAMAGE = 1.5;
    /**
     * The hardest an elite's bonus lifts a blow, once the difficulty has scaled it: a refitted ram cart's run-over on Normal. Normal is never clipped,
     * and on Hard a refit's bonus stops short of killing Protection IV netherite from full health.
     */
    public static final float ELITE_BLOW_CEILING = 66;
    /** Times an elite's loot table is rolled again on top of its usual drops. */
    public static final int ELITE_EXTRA_LOOT_ROLLS = 1;

    public static final double HASTENED_SPEED = 0.35;
    /** Hastened, for a mob already too quick to hit at its own pace, such as the Marionette's dancer. */
    public static final double HASTENED_SPEED_QUICK = 0.15;
    public static final int WARD_CHARGES = 3;
    /** Ticks without being hit for a ward to regrow one charge. */
    public static final int WARD_REGROWTH_TICKS = 200;
    public static final double VAMPIRIC_SHARE = 0.5;
    public static final int VOID_TOUCHED_WITHER_TICKS = 100;
    public static final int VOID_TOUCHED_WITHER_AMPLIFIER = 1;
    public static final int SPLITTING_COPIES = 2;
    public static final double SPLITTING_HEALTH = 0.5;

    /** A newcomer to an uncleared dungeon brings this share of its base mob count as reinforcements. */
    public static final double REINFORCEMENT_SHARE = 0.6;
    /** A dungeon counts as cleared once this share of the mobs it held have died. */
    public static final double CLEARED_SHARE = 0.8;
    /** Reinforcements only take shape this far from every player, and out of their sight. */
    public static final double REINFORCEMENT_CLEARANCE = 16;
    public static final double REINFORCEMENT_SIGHT = 48;
    /** The part of a wave a pet that fights brings the first time it comes into a dungeon or district not yet cleared: a Small made creature's. */
    public static final double PET_WAVE_SHARE = 0.02;

    /** Fragments of the Daedalus carving each dungeon holds in its chests, by size from small to large. */
    public static final int[] CARVING_FRAGMENTS = { 1, 2, 4 };
    /** Dungeons of the first depth hold no fragments, so the carving starts once players go deeper. */
    public static final int FIRST_CARVING_DIFFICULTY = 2;
    /** From this depth on, a dungeon holds one fragment more than its size gives. */
    public static final int BONUS_CARVING_DIFFICULTY = 4;

    /**
     * Fragments of the Daedalus carving a dungeon of this size and difficulty holds in its chests.
     */
    public static int carvingFragments(DungeonSize size, int difficulty)
    {
        if (difficulty < FIRST_CARVING_DIFFICULTY)
            return 0;
        return CARVING_FRAGMENTS[size.ordinal()] + (difficulty >= BONUS_CARVING_DIFFICULTY ? 1 : 0);
    }

    /**
     * An elite's blow: half again as hard, its bonus never lifting it past {@link #ELITE_BLOW_CEILING} nor taking from one already past it.
     */
    public static float eliteBlow(float amount)
    {
        return (float) Math.min(amount * ELITE_DAMAGE, Math.max(amount, ELITE_BLOW_CEILING));
    }

    private DungeonBalance()
    {
    }
}
