package net.voxelindustry.voidheart.client.render.carving;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CarvingGlowTest
{
    private static final float HEART_U = 24;
    private static final float HEART_V = 38;
    private static final long SEED = 42;
    private static final float WHOLE = Float.POSITIVE_INFINITY;

    @Test
    void atRestTheLinesGlowFaintlyAndUnevenly()
    {
        float least = 1;
        float most = 0;
        double sum = 0;
        int count = 0;
        for (int v = 0; v < 64; v++)
            for (int u = 0; u < 48; u++)
            {
                float rest = CarvingGlow.amount(u, v, HEART_U, HEART_V, 0, WHOLE, SEED);
                assertTrue(rest >= 0 && rest <= 1);
                least = Math.min(least, rest);
                most = Math.max(most, rest);
                sum += rest;
                count++;
            }
        assertTrue(sum / count < 0.4, "the lines glow " + sum / count + " on average");
        assertTrue(most - least > 0.15, "the glow spans only " + least + " to " + most);
    }

    @Test
    void pulsesRunOutFromTheHeart()
    {
        // The crest that sits at one distance from the heart lies further out a little later
        float near = CarvingGlow.amount(24, 30, HEART_U, HEART_V, 100, WHOLE, SEED);
        int crest = -1;
        float best = -1;
        for (int t = 0; t < 200; t++)
        {
            float at = CarvingGlow.amount(24, 30, HEART_U, HEART_V, t, WHOLE, SEED);
            if (at > best)
            {
                best = at;
                crest = t;
            }
        }
        assertTrue(best > near || crest == 100);
        float rest = CarvingGlow.amount(24, 30, HEART_U, HEART_V, crest + 60, WHOLE, SEED);
        assertTrue(best - rest > 0.2, "a pulse should stand out, " + best + " against " + rest);
    }

    @Test
    void becomingWholeTheLightRunsOutFromTheHeart()
    {
        assertEquals(0, CarvingGlow.amount(24, 5, HEART_U, HEART_V, 0, 5, SEED));
        float atFront = CarvingGlow.amount(24, 38 - 9, HEART_U, HEART_V, 0, 10, SEED);
        assertTrue(atFront > 0.9, "the passing front should flare, " + atFront);
        float later = CarvingGlow.amount(24, 38 - 9, HEART_U, HEART_V, 0, 200, SEED);
        assertTrue(later < 0.8, "the flare should settle, " + later);
    }
}
