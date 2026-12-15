package net.voxelindustry.voidheart.common.invasion.keep.apostle;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApostleFightTest
{
    @Test
    void theCourtRunsFromTheStartAndTheRestJoinByThirds()
    {
        assertThat(ApostleFight.parts(1, 0)).isEqualTo(ApostleFight.COURT);
        assertThat(ApostleFight.parts(0.7, 0)).isEqualTo(ApostleFight.COURT);
        assertThat(ApostleFight.parts(0.6, 0)).isEqualTo(ApostleFight.COURT | ApostleFight.UNMAKING);
        assertThat(ApostleFight.parts(0.2, 0)).isEqualTo(ApostleFight.COURT | ApostleFight.UNMAKING | ApostleFight.FERVOUR);
    }

    @Test
    void aPartBegunKeepsGoingThoughItHeals()
    {
        int begun = ApostleFight.parts(0.3, 0);
        assertThat(ApostleFight.parts(0.9, begun)).isEqualTo(ApostleFight.COURT | ApostleFight.UNMAKING | ApostleFight.FERVOUR);
    }

    @Test
    void everyDoubleTurnsAFaceOfItsOwn()
    {
        for (int real = 0; real < ApostleBalance.FACES; real++)
        {
            var faces = new IntOpenHashSet();
            faces.add(real);
            for (int which = 0; which < ApostleBalance.DOUBLES; which++)
                assertThat(faces.add(ApostleFight.doubleFace(real, which))).isTrue();
        }
    }

    @Test
    void theCourtNeverPutsTwoOnOneSpot()
    {
        for (long roll = -20; roll < 20; roll++)
        {
            int[] spots = ApostleFight.courtSpots(4, ApostleBalance.DOUBLES, roll);
            assertThat(spots).hasSize(4).doesNotHaveDuplicates();
            assertThat(spots).containsOnly(0, 1, 2, 3);
        }
    }

    @Test
    void facesTurnWithinTheirWindow()
    {
        for (long roll = -50; roll < 50; roll += 7)
            assertThat(ApostleFight.faceTurnIn(roll)).isBetween(ApostleBalance.FACE_TURN_MIN, ApostleBalance.FACE_TURN_MAX);
    }
}
