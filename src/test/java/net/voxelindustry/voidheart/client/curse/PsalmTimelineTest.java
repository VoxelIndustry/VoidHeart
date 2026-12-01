package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PsalmTimelineTest
{
    // The top of a player's raised hand, from their feet
    private static final float HAND_REACH = 2.1F;

    @Test
    void climbsOutSteadilyAndStaysOut()
    {
        float depth = PsalmTimeline.depth(0);
        assertThat(depth).as("hidden while the dirt first stirs").isGreaterThanOrEqualTo(HAND_REACH);
        for (int tick = 1; tick < PsalmTimeline.STANDING + 40; tick++)
        {
            float next = PsalmTimeline.depth(tick);
            assertThat(next).isLessThanOrEqualTo(depth);
            depth = next;
        }
        assertThat(PsalmTimeline.depth(PsalmTimeline.STANDING)).isZero();
        assertThat(PsalmTimeline.depth(PsalmTimeline.HAND_AT + 8)).as("its hands above the ground").isLessThan(HAND_REACH);
    }

    @Test
    void handsComeUpFirstThenReachAhead()
    {
        assertThat(PsalmTimeline.armPitch(PsalmTimeline.HAND_AT, 0)).isLessThan(-150);
        assertThat(PsalmTimeline.armPitch(PsalmTimeline.STANDING, 0)).isEqualTo(PsalmTimeline.ARMS_REACHING);
        assertThat(PsalmTimeline.armPitch(PsalmTimeline.SHOULDERS, 0)).as("clawing in turn").isNotEqualTo(PsalmTimeline.armPitch(PsalmTimeline.SHOULDERS, 1));
        for (int side = 0; side < 2; side++)
            assertThat(PsalmTimeline.armPitch(PsalmTimeline.STANDING - 1, side)).as("its arms settled before it walks")
                    .isCloseTo(PsalmTimeline.ARMS_REACHING, within(4F));
        assertThat(PsalmTimeline.lean(PsalmTimeline.STANDING + 100)).isEqualTo(PsalmTimeline.SLOUCH);
        assertThat(PsalmTimeline.walking(PsalmTimeline.STANDING - 1)).isFalse();
        assertThat(PsalmTimeline.walking(PsalmTimeline.STANDING)).isTrue();
    }
}
