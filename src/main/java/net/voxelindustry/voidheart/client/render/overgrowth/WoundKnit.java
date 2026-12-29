package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SutureRules;

/**
 * How the filaments of a Monstrance's rings knit over the hole its eye leaves: ring by ring from the outermost in, one after another round it, each laid
 * across as a chord that passes the middle nearer the further in its ring is. What looks out of the hole shuts a pair at a time as they do. In pixels, in
 * the flower's own frame. Pure.
 */
final class WoundKnit
{
    /** How many filaments beside one another are on their way over at once. */
    private static final float TOGETHER = 5;
    /** How far over the dark the outermost ring's lie, how much further each ring in does and any two of one ring apart, and how much the middle of one bulges. */
    private static final float LIES = 1.2F, OVER = 0.9F, UNEVEN = 0.8F, BULGES = 1.8F;
    /** How far past its nearest to the middle one goes, for how far that is from its foot. */
    private static final float PAST = 1.75F;
    /** How far round the knot is drawn as it shuts, in radians, how much of its width it keeps and how much further it bulges. */
    private static final float DRAWN = 0.9F, KEEPS = 0.8F, HEAPS = 2.4F;
    /** How far apart the turns of those of one ring are, so that no two lie at one height. */
    private static final float GOLDEN = 0.618034F;

    /** Where each of what looks out lies, for how wide the hole is, from the last to shut to the first, and how large it is: 1 for a wide one. */
    private static final float[][] EYES = { { -0.02F, 0.52F, 1 }, { 0.16F, -0.24F, 0 }, { -0.44F, -0.17F, 1 }, { 0.28F, -0.73F, 0 }, { 0.75F, -0.27F, 0 }, { -0.58F, -0.76F, 1 },
            { -0.78F, 0.44F, 0 }, { 0.89F, 0.25F, 0 }, { -0.21F, 0.95F, 0 } };

    record Eye(float x, float z, boolean wide)
    {
    }

    private WoundKnit()
    {
    }

    /** How far over one filament is bent, from 0 to 1. @param ring from the innermost out */
    static float bent(int ring, int rings, int thread, int threads, float knit)
    {
        float turn = knit * rings - (rings - 1 - ring);
        return Math.clamp((turn * (threads + TOGETHER) - thread) / TOGETHER, 0, 1);
    }

    /**
     * Where one laid across has its foot, its middle and its end, three numbers each.
     *
     * @param way  where round the hole its foot is, in radians, and {@code foot} how far from the middle
     * @param hole half as wide as the hole is
     * @param shut how far the knot is drawn shut, from 0 to 1
     */
    static float[] laid(float way, float foot, float hole, int ring, int rings, int thread, float shut)
    {
        float nearest = hole * (ring + 0.4F) / rings, to = Mth.sqrt(Math.max(0, foot * foot - nearest * nearest));
        // Toward where it passes the middle nearest, off to one side of straight across
        float side = (float) Math.asin(Math.min(1, nearest / foot)), sin = Mth.sin(way + Mth.PI - side), cos = -Mth.cos(way + Mth.PI - side);
        float x = Mth.sin(way) * foot, z = -Mth.cos(way) * foot;
        float height = HeartLumps.THROAT + LIES + (rings - 1 - ring) * OVER + (thread * GOLDEN % 1) * UNEVEN;
        var at = new float[] { x, HeartLumps.THROAT - 1, z, x + sin * to, height + BULGES, z + cos * to, x + sin * to * PAST, height, z + cos * to * PAST };
        if (shut <= 0)
            return at;
        for (int i = 0; i < 9; i += 3)
        {
            float far = Mth.sqrt(at[i] * at[i] + at[i + 2] * at[i + 2]), inner = 1 - Math.min(1, far / foot);
            float turned = shut * DRAWN * (i == 0 ? 0 : 1), keeps = i == 0 ? 1 : Mth.lerp(shut, 1, KEEPS), s = Mth.sin(turned), c = Mth.cos(turned);
            float ax = at[i] * keeps, az = at[i + 2] * keeps;
            at[i] = ax * c - az * s;
            at[i + 2] = ax * s + az * c;
            at[i + 1] += i == 0 ? 0 : shut * HEAPS * inner;
        }
        return at;
    }

    static Eye eye(int which, float hole)
    {
        var at = EYES[which];
        return new Eye(Math.round(at[0] * (hole - 2)), Math.round(at[1] * (hole - 2)), at[2] > 0);
    }

    /** How far one of what looks out still is open, from 0 to 1, by how much is knit. */
    static float looks(int which, float knit)
    {
        return Math.clamp(((1 - knit) * SutureRules.EYES - which) * 2, 0, 1);
    }
}
