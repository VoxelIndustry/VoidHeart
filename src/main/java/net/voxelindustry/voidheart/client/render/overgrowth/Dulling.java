package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * In what order a Monstrance's colour goes while a Barren graft takes on its stem: out along the stem from the cut and through the leaves at its foot, then
 * its sepals, its petals from the lowest up, its rings from the outermost in, and its eye last. All by how far the graft has taken, from 0 to 1. Pure.
 */
final class Dulling
{
    /** In how many steps its heart's sheet greys. */
    static final int STAGES = 4;
    /** What a green turns to on its way, on a sheet of greys: past that it is drawn off a paler one. */
    static final int GREY = 0xFFA6A2AC;

    /** By when its stem is grey to both ends, how ragged and how wide the edge of that is, in blocks, and in how many steps it goes. */
    private static final float STEM = 0.42F, STEM_RAGGED = 0.7F, STEM_FADES = 0.5F;
    private static final int   STEM_STEPS = 3;
    /** When the first and the last leaf at its foot goes. */
    private static final float LEAVES = 0.06F, LEAVES_BY = 0.3F;
    private static final int   LEAF_COUNT = 6;
    private static final float SEPALS = 0.36F, SEPALS_BY = 0.56F;
    /** When its lowest petal starts to go and its top one is gone, and how long each takes. */
    private static final float PETALS = 0.4F, PETALS_BY = 0.84F, PETAL = 0.18F;
    private static final float RINGS = 0.62F, RINGS_BY = 0.9F;
    private static final float EYE = 0.84F, EYE_BY = 0.99F;

    private Dulling()
    {
    }

    /** @param away how far along its stem a place is from the cut, {@code farthest} its far end, both in blocks */
    static float stem(float dull, float away, float farthest, int odd)
    {
        float front = dull / STEM * (farthest + STEM_RAGGED + STEM_FADES);
        return (float) Math.floor(Math.clamp((front - away - hash(odd) * STEM_RAGGED) / STEM_FADES, 0, 1) * STEM_STEPS) / STEM_STEPS;
    }

    /** Whether one of the leaves at its foot is. */
    static boolean leaf(float dull, int leaf)
    {
        return dull > Mth.lerp((leaf * 5 % LEAF_COUNT) / (LEAF_COUNT - 1F), LEAVES, LEAVES_BY);
    }

    /** Whether a piece of its sepals is. */
    static boolean sepal(float dull, int odd)
    {
        return dull >= SEPALS + hash(odd) * (SEPALS_BY - SEPALS);
    }

    /** @param angle a petal's place in the wheel, from the top round, in radians */
    static float petal(float dull, float angle)
    {
        float from = Mth.lerp((1 + Mth.cos(angle)) / 2, PETALS, PETALS_BY - PETAL);
        return Math.clamp((dull - from) / PETAL, 0, 1);
    }

    /** Whether a filament is. @param out how far out its ring is among them, from 0 */
    static boolean thread(float dull, float out, int odd)
    {
        return dull > Mth.lerp(Math.clamp(1 - out + (hash(odd) - 0.5F) * 0.7F, 0, 1), RINGS, RINGS_BY);
    }

    /** How grey the dark its rings stand in and its lids are, up to {@link #STAGES}. */
    static int rings(float dull)
    {
        return stage(dull, RINGS, RINGS_BY);
    }

    /** How clouded its eye is. */
    static int eye(float dull)
    {
        return stage(dull, EYE, EYE_BY);
    }

    private static int stage(float dull, float from, float by)
    {
        return dull <= from ? 0 : Math.min(STAGES, 1 + (int) ((dull - from) / (by - from) * STAGES));
    }

    /** What a colour of its own turns to: no hue and little contrast, neither charred nor white as stone. */
    static int grey(int color)
    {
        float light = (ARGB.red(color) + ARGB.green(color) + ARGB.blue(color)) / 3F * 0.56F + 78;
        return ARGB.color(ARGB.alpha(color), Math.round(light), Math.round(light * 0.975F), Math.round(light * 1.03F));
    }

    private static float hash(int odd)
    {
        int hashed = odd * 374761393 + 1274126177;
        hashed = (hashed ^ hashed >>> 13) * 1103515245;
        return ((hashed ^ hashed >>> 16) & 0xFFFF) / 65536F;
    }
}
