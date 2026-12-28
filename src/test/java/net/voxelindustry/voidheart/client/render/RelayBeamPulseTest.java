package net.voxelindustry.voidheart.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelayBeamPulseTest
{
    private static final float TRUNK   = 2.4F;
    private static final float THREADS = 0.4F;

    @Test
    void aPulseCrossesTheSplitUnbroken()
    {
        for (float pulse = 0; pulse < 1; pulse += 0.01F)
            assertEquals(RelayBeamRender.swell(TRUNK - 0.001F, pulse, TRUNK, THREADS), RelayBeamRender.swell(TRUNK + 0.001F, pulse, TRUNK, THREADS), 0.02F,
                    "The beam and its threads should swell alike at the split, pulse at " + pulse);
        // The last pulse is at the split as the next leaves the source
        assertEquals(RelayBeamRender.swell(TRUNK, 0.999F, TRUNK, THREADS), RelayBeamRender.swell(TRUNK, 0, TRUNK, THREADS), 0.02F);
        assertTrue(RelayBeamRender.swell(TRUNK, 0, TRUNK, THREADS) > 0.99F);
    }

    @Test
    void aPulseReachesTheTipsAndIsGoneBeforeTheNextSplit()
    {
        for (float threads : new float[] { 0.3F, 0.65F, 1.2F })
        {
            assertTrue(RelayBeamRender.swell(TRUNK + threads, RelayBeamRender.THREAD_PULSE, TRUNK, threads) > 0.99F);
            // Without the next pulse, still far up a long beam, nothing is left at the tips
            assertTrue(RelayBeamRender.swell(TRUNK + threads, 0.7F, TRUNK, threads) < 0.02F, "The pulse should have run out of threads " + threads + " long");
        }
    }

    @Test
    void aBeamWithoutThreadsHasOnePulse()
    {
        assertTrue(RelayBeamRender.swell(TRUNK, 0, TRUNK, 0) < 0.01F);
        assertEquals(0, RelayBeamRender.swell(TRUNK, -1, TRUNK, THREADS));
    }
}
