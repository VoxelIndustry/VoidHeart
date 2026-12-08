package net.voxelindustry.voidheart.common.content.geode;

/**
 * A singing crystal's song. It wakes once a player comes within {@link #SING_RANGE}, then hums once every {@link #PERIOD_TICKS}, its light swelling and
 * falling with each hum. Within {@link #SWAY_RANGE} the song sways and blurs the view and muffles every other sound, more the closer one stands and the
 * louder the hum. Pure, so the server's light and the client's sway keep the same time.
 */
public final class SingingPulse
{
    public static final int SING_RANGE = 12;
    public static final int SWAY_RANGE = 8;
    public static final int PERIOD_TICKS = 70;
    /** The light's steps as the block shows them, from dim to bright. */
    public static final int LEVELS = 3;
    /** How much of the sway is left between hums, so it never quite stills while one stands near. */
    private static final float SWAY_FLOOR = 0.35F;
    /** What other sounds keep of their volume at the crystal's foot. */
    public static final float MUFFLED_VOLUME = 0.5F;

    private SingingPulse()
    {
    }

    /**
     * Where a crystal is in its hum, from 0 as it begins to 1 as the next begins. Crystals are set apart by where they stand, so two never hum as one.
     */
    public static float phase(long gameTime, long seed)
    {
        return Math.floorMod(gameTime + Math.floorMod(seed, PERIOD_TICKS), PERIOD_TICKS) / (float) PERIOD_TICKS;
    }

    /**
     * How loud and bright the hum is at that phase: it swells quickly, holds, then fades.
     */
    public static float intensity(float phase)
    {
        float swell = (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2));
        return (float) Math.pow(swell, 0.7);
    }

    /**
     * The light step a block shows for that intensity.
     */
    public static int level(float intensity)
    {
        return Math.min(LEVELS - 1, (int) (intensity * LEVELS));
    }

    /**
     * Whether the hum begins this tick.
     */
    public static boolean humsAt(long gameTime, long seed)
    {
        return Math.floorMod(gameTime + Math.floorMod(seed, PERIOD_TICKS), PERIOD_TICKS) == 0;
    }

    /**
     * How strongly the song takes someone standing that far off, from 0 at the edge of {@link #SWAY_RANGE} to 1 at the crystal.
     */
    public static float sway(double distance, float intensity)
    {
        if (distance >= SWAY_RANGE)
            return 0;
        float closeness = (float) (1 - distance / SWAY_RANGE);
        return closeness * (SWAY_FLOOR + (1 - SWAY_FLOOR) * intensity);
    }

    /**
     * What other sounds keep of their volume under a sway that strong.
     */
    public static float volume(float sway)
    {
        float muffle = Math.min(1, sway * 1.6F);
        return 1 - (1 - MUFFLED_VOLUME) * muffle;
    }
}
