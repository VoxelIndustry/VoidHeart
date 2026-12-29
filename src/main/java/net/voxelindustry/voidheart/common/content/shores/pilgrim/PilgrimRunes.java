package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;

/**
 * A pilgrim's eleven chest runes are its life: one breaks at each eleventh of its health spent. Each break makes it bleed faster and rest less between its
 * moves, every few breaks its pattern grows a step, and every few its muster rises out of the blood pooled in its hall. Pure, so it can be tested without a
 * world.
 */
public final class PilgrimRunes
{
    public static final int RUNES = 11;

    /** Its muster rises from the blood at every this many runes broken, never with the last, which is its fall. */
    public static final int   WAVE_EVERY = 3;
    /** The share of a muster's wave in the field that rises in the hall. */
    public static final float HALL_SHARE = 0.5F;

    /** Its pattern grows a step at every this many runes broken, up to {@link #STEPS} steps. */
    public static final int STEP_EVERY = 4;
    public static final int STEPS      = 3;

    /** How long it rests between its moves with its runes whole, and with all but the last broken. */
    public static final int REST_WHOLE  = 45;
    public static final int REST_BROKEN = 20;

    /** From how many runes broken it follows each move with a second before it rests. */
    public static final int CHAINS_FROM = 5;

    /** How near it, flat, a fighter stands to be at its side, and how many ticks they may stay there before it drives them off. */
    public static final double BESIDE  = 4;
    public static final int    LINGERS = 60;

    /** How often black blood pools under it with its runes whole, and with all but the last broken. */
    public static final int POOL_WHOLE  = 60;
    public static final int POOL_BROKEN = 12;

    /** How much faster it bleeds for each rune broken. */
    public static final float BLEED_PER_RUNE = 0.3F;

    /** Health a hair under a threshold still counts as past it, so the health that breaks a rune breaks it however it rounds. */
    private static final float EPSILON = 1.0E-4F;

    private PilgrimRunes()
    {
    }

    /** How many of its runes have broken with so much of its health left. */
    public static int broken(float health, float maxHealth)
    {
        if (maxHealth <= 0 || health <= 0)
            return RUNES;
        float spent = 1 - Math.min(health, maxHealth) / maxHealth;
        return Math.clamp((int) Math.floor(spent * RUNES + EPSILON), 0, RUNES);
    }

    /** The health it is left with once so many runes have broken: the threshold the last of them broke at. */
    public static float healthAt(int broken, float maxHealth)
    {
        return maxHealth * (RUNES - Math.clamp(broken, 0, RUNES)) / RUNES;
    }

    /** Whether breaking this rune, counted from one, calls its muster out of the blood. */
    public static boolean callsWave(int broken)
    {
        return broken > 0 && broken < RUNES && broken % WAVE_EVERY == 0;
    }

    /** How many waves rise as its runes go from so many broken to so many more, at once if a blow breaks several. */
    public static int wavesBetween(int from, int to)
    {
        int waves = 0;
        for (int rune = from + 1; rune <= to; rune++)
        {
            if (callsWave(rune))
                waves++;
        }
        return waves;
    }

    /** How far its pattern has grown, from 0 with its runes whole to {@link #STEPS} - 1. */
    public static int step(int broken)
    {
        return Math.min(STEPS - 1, Math.clamp(broken, 0, RUNES) / STEP_EVERY);
    }

    /** How long it rests between its moves with so many runes broken. */
    public static int rest(int broken)
    {
        return lerp(broken, REST_WHOLE, REST_BROKEN);
    }

    /** Whether it follows a move with a second at once with so many runes broken. */
    public static boolean chains(int broken)
    {
        return broken >= CHAINS_FROM;
    }

    /** How many of its fighters a move is aimed at with so many in its hall: one alone, and one more for every two there. */
    public static int aims(int fighters)
    {
        return fighters <= 0 ? 0 : Math.min(fighters, 1 + fighters / 2);
    }

    /** How long a fighter has kept to its side after another tick there or away: away, they are forgotten twice as fast. */
    public static int beside(int ticks, boolean near)
    {
        return near ? ticks + 1 : Math.max(0, ticks - 2);
    }

    /**
     * Places in a ring round a point, evenly spread from a turn in radians, as x and z.
     */
    public static double[][] ring(double x, double z, double radius, int count, double turn)
    {
        double[][] places = new double[count][];
        for (int i = 0; i < count; i++)
        {
            double angle = turn + Math.TAU * i / count;
            places[i] = new double[] { x + Math.cos(angle) * radius, z + Math.sin(angle) * radius };
        }
        return places;
    }

    /** How often black blood pools under it with so many runes broken. */
    public static int poolEvery(int broken)
    {
        return lerp(broken, POOL_WHOLE, POOL_BROKEN);
    }

    /** How fast black blood runs off it with so many runes broken, as a share of how it runs with them whole. */
    public static float bleed(int broken)
    {
        return 1 + BLEED_PER_RUNE * Math.clamp(broken, 0, RUNES);
    }

    /** How many Taken rise in its hall with so many of its muster's kilns standing and so many captives left in the pens to make them of. */
    public static int hallWave(int kilnsStanding, int captivesLeft)
    {
        int field = ShoresArmy.WAVE * Math.clamp(kilnsStanding, 0, ShoresMuster.KILNS) / ShoresMuster.KILNS;
        return Math.max(0, Math.min(Math.round(field * HALL_SHARE), captivesLeft));
    }

    private static int lerp(int broken, int whole, int lastLeft)
    {
        float share = Math.clamp(broken, 0, RUNES - 1) / (float) (RUNES - 1);
        return Math.round(whole + (lastLeft - whole) * share);
    }
}
