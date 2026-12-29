package net.voxelindustry.voidheart.client.render.overgrowth;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.MonstrancePosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SutureRules;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

/** How the filaments of a Monstrance knit over the hole its eye leaves, and who looks out of it. */
class WoundKnitTest
{
    private static final int RINGS = 4, THREADS = 28;

    @Test
    void theyBendRingByRingFromTheOutermostIn()
    {
        for (int ring = 0; ring < RINGS; ring++)
            for (int thread = 0; thread < THREADS; thread++)
            {
                assertThat(WoundKnit.bent(ring, RINGS, thread, THREADS, 0)).isZero();
                assertThat(WoundKnit.bent(ring, RINGS, thread, THREADS, 1)).isEqualTo(1);
                float before = 0;
                for (float knit = 0; knit <= 1; knit += 0.01F)
                {
                    float bent = WoundKnit.bent(ring, RINGS, thread, THREADS, knit);
                    assertThat(bent).isGreaterThanOrEqualTo(before);
                    if (bent > 0 && ring < RINGS - 1)
                        assertThat(WoundKnit.bent(ring + 1, RINGS, THREADS - 1, THREADS, knit)).as("all of the ring outside it lie already").isEqualTo(1);
                    before = bent;
                }
            }
    }

    @Test
    void theyLieAcrossTheHoleAndNoTwoOfARingAtOneHeight()
    {
        for (int size = 0; size <= MonstrancePosture.LARGEST; size++)
        {
            float hole = MonstrancePosture.eye(size);
            for (int ring = 0; ring < RINGS; ring++)
            {
                float foot = hole + 1 + ring * 1.5F;
                var heights = new HashSet<Integer>();
                for (int thread = 0; thread < THREADS; thread++)
                {
                    var laid = WoundKnit.laid(thread * Mth.TWO_PI / THREADS, foot, hole, ring, RINGS, thread, 0);
                    assertThat(Mth.sqrt(laid[0] * laid[0] + laid[2] * laid[2])).as("its foot stays").isCloseTo(foot, org.assertj.core.api.Assertions.within(0.01F));
                    assertThat(Mth.sqrt(laid[3] * laid[3] + laid[5] * laid[5])).as("it passes over the hole").isLessThan(hole);
                    assertThat(Mth.sqrt(laid[6] * laid[6] + laid[8] * laid[8])).as("and comes down on its rim").isLessThan(foot + 2);
                    assertThat(laid[4]).isGreaterThan(HeartLumps.THROAT);
                    heights.add(Math.round(laid[7] * 1000));
                }
                assertThat(heights).hasSize(THREADS);
            }
        }
    }

    @Test
    void theKnotIsDrawnTighterThanTheLace()
    {
        var open = WoundKnit.laid(1, 14, 10, 2, RINGS, 5, 0);
        var shut = WoundKnit.laid(1, 14, 10, 2, RINGS, 5, 1);
        assertThat(Math.hypot(shut[6], shut[8])).isLessThan(Math.hypot(open[6], open[8]));
        assertThat(shut[4]).isGreaterThan(open[4]);
        assertThat(shut[0]).isEqualTo(open[0]);
    }

    @Test
    void asManyLookOutAsAreLeftAndNoneLieOverAnother()
    {
        for (int size = 0; size <= MonstrancePosture.LARGEST; size++)
        {
            float hole = MonstrancePosture.eye(size);
            for (int a = 0; a < SutureRules.EYES; a++)
            {
                var one = WoundKnit.eye(a, hole);
                assertThat(Math.hypot(one.x(), one.z()) + 1.5).as("size " + size + ", the " + a + "th inside the hole").isLessThan(hole);
                for (int b = 0; b < a; b++)
                {
                    var other = WoundKnit.eye(b, hole);
                    float wide = (one.wide() ? 2.5F : 1.5F) + (other.wide() ? 2.5F : 1.5F);
                    assertThat(Math.abs(one.x() - other.x()) >= wide || Math.abs(one.z() - other.z()) >= 3).as("size " + size + ", " + a + " beside " + b).isTrue();
                }
            }
        }
        for (float knit = 0; knit <= 1; knit += 0.003F)
        {
            float at = knit;
            long looking = java.util.stream.IntStream.range(0, SutureRules.EYES).filter(which -> WoundKnit.looks(which, at) > 0).count();
            assertThat(looking).isEqualTo(SutureRules.eyes(knit));
        }
    }
}
