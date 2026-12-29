package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * How a Monstrance stands: a bud's stem straightened and drawn up until its flower is upright, taller and wider at each size. A size is a stage of its
 * overgrowth, or what is between two of them while it grows. Pure, so what is struck and what is drawn agree.
 *
 * @param stem  what it stands on
 * @param size  from 0 as it opens to 4
 * @param thick how thick its stem is, for a bud's
 */
public record MonstrancePosture(GreatStem stem, float size, float thick)
{
    /** The largest size there is. */
    public static final int LARGEST = OvergrowthStage.values().length - 1;

    // By size
    private static final float[] STRAIGHT = { 4.3F, 4.6F, 5.2F, 5.9F, 6.5F };
    private static final float[] CROOK    = { 1.6F, 1.7F, 1.9F, 2.1F, 2.3F };
    private static final float[] THICK    = { 1.1F, 1.25F, 1.5F, 1.75F, 2 };
    /** How far its petals reach from its heart, in blocks: with none yet, its sepals do. */
    private static final float[] REACH    = { 1.6F, 3, 4, 5, 6 };
    /** How wide its eye and the dark round it are, half of each, in pixels. */
    private static final float[] EYE      = { 8, 9, 10, 12, 13 };
    private static final float[] THROAT   = { 13, 15, 17, 20, 22 };

    /** How far its heart lies ahead of the end of its stem, in blocks. */
    public static final float HEART = 9 / 16F;
    /** How far down and up it tips to look at somebody, in degrees. The rest of the way its eye goes. */
    static final float TIPS_DOWN = 26, TIPS_UP = 14;

    /**
     * @param age  for how long it has been opening, in ticks
     * @param gaze how far up from level it has to look, in degrees
     */
    public static MonstrancePosture at(float age, float size, float gaze)
    {
        float drawn = MonstranceOpening.drawn(age);
        var bud = BudPosture.at(BudPosture.GROWS, gaze);
        var from = bud.stem();
        float bend = 90 - Math.clamp(gaze, -TIPS_DOWN, TIPS_UP);
        return new MonstrancePosture(new GreatStem(Mth.lerp(drawn, from.straight(), by(STRAIGHT, size)), Mth.lerp(drawn, from.crook(), by(CROOK, size)),
                Mth.lerp(drawn, from.bend(), bend), 0), size, Mth.lerp(drawn, 1, by(THICK, size)));
    }

    private static float by(float[] sizes, float size)
    {
        int under = Math.clamp((int) size, 0, LARGEST - 1);
        return Mth.lerp(Math.clamp(size, 0, LARGEST) - under, sizes[under], sizes[under + 1]);
    }

    public static float reach(float size)
    {
        return by(REACH, size);
    }

    /** Half as wide as its eye is, in pixels: whole ones, or its ball would be cut anew at every step. */
    public static int eye(float size)
    {
        return Math.round(by(EYE, size));
    }

    public static float throat(float size)
    {
        return by(THROAT, size);
    }

    /** How far out ahead of its foot, and how high, its heart is, in blocks. */
    public float heartOut()
    {
        return stem.out(1) + Mth.sin(stem.over(1)) * HEART;
    }

    public float heartUp()
    {
        return stem.up(1) + Mth.cos(stem.over(1)) * HEART;
    }

    /** How high it stands in all, its petals' tips included. */
    static float top(int size)
    {
        return at(MonstranceOpening.ENDS, size, 0).heartUp() + reach(size);
    }
}
