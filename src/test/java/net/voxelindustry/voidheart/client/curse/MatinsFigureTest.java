package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.client.curse.MatinsFigure.*;
import static org.assertj.core.api.Assertions.assertThat;

class MatinsFigureTest
{
    // The sleeper's eyes, seen from the figure's feet: standing past the foot of the bed, or on its foot against a wall
    private static final float[][] CAMERAS  = { { 2, 1.04F }, { 1, 0.48F } };
    private static final float[]   CEILINGS = { 2.4F, 2.6F, 3, 3.5F, 4 };

    @Test
    void itsHeadAndShouldersStayUnderTheCeiling()
    {
        for (float ceiling : CEILINGS)
        {
            var pose = pose(ceiling, 2, 1.04F, 0);
            assertThat(pose.headTop()).as("head under %s", ceiling).isLessThanOrEqualTo(ceiling - CEILING_CLEAR);
            assertThat(pose.shoulderY()).as("shoulders under %s", ceiling).isLessThan(ceiling - NECK);
        }
    }

    @Test
    void itFitsEveryRoomItStandsInButNotOnTheBedOfATwoHighOne()
    {
        for (float ceiling : CEILINGS)
            assertThat(fits(ceiling)).as("fits under %s", ceiling).isTrue();
        // On the mattress of a room two blocks high, the ceiling is 1.4375 over its feet
        assertThat(fits(1.4375F)).isFalse();
    }

    @Test
    void itIsTooTallForAnOrdinaryRoom()
    {
        // Upright, its head would go through a three block ceiling, so it has to bow under it
        float upright = LEG + TORSO + NECK + HEAD_H;
        assertThat(upright).isGreaterThan(3);
        assertThat(pose(3, 2, 1.04F, 0).headPitch()).isGreaterThan(HEAD_BOW);
    }

    @Test
    void itLooksDownAtTheSleeperEvenUnderOpenSky()
    {
        assertThat(pose(4, 2, 1.04F, 0).headPitch()).isGreaterThanOrEqualTo(HEAD_BOW);
    }

    @Test
    void leaningInBringsItsFaceBeforeTheSleepersEyes()
    {
        for (var camera : CAMERAS)
            for (float ceiling : CEILINGS)
            {
                var head = pose(ceiling, camera[0], camera[1], 1).head();
                float distance = (float) Math.hypot(camera[0] - head[0], camera[1] - head[1]);
                assertThat(distance).as("face at %s under %s", camera[0], ceiling).isBetween(0.25F, 0.8F);
                assertThat(head[0]).as("face never past the eyes").isLessThanOrEqualTo(camera[0] + 0.05F);
                assertThat(head[1]).as("face over the eyes").isGreaterThan(camera[1]);
            }
    }

    @Test
    void itComesCloserAllTheWayIn()
    {
        for (var camera : CAMERAS)
        {
            float last = Float.MAX_VALUE;
            for (int step = 0; step <= 10; step++)
            {
                var head = pose(3, camera[0], camera[1], step / 10F).head();
                float distance = (float) Math.hypot(camera[0] - head[0], camera[1] - head[1]);
                assertThat(distance).isLessThanOrEqualTo(last + 0.01F);
                last = distance;
            }
        }
    }

    @Test
    void itsFaceTurnsToTheSleeperAtTheEnd()
    {
        var pose = pose(3, 2, 1.04F, 1);
        var neck = pose.neck();
        float toEyes = (float) Math.toDegrees(Math.atan2(neck[1] - 1.04F, 2 - neck[0]));
        assertThat(pose.headPitch()).isCloseTo(toEyes, org.assertj.core.data.Offset.offset(0.5F));
    }
}
