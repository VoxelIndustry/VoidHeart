package net.voxelindustry.voidheart.client.body.bearing;

import net.voxelindustry.voidheart.common.content.body.bearing.Splinters;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SplinterDriftTest
{
    private static void ticks(SplinterDrift drift, float yaw, int lit, int count)
    {
        for (int tick = 0; tick < count; tick++)
            drift.tick(yaw, lit);
    }

    @Test
    void theyTrailATurnTheOtherWayAndCatchUp()
    {
        var drift = new SplinterDrift();
        ticks(drift, 170, 0, 5);
        assertThat(drift.trail(3, 1)).as("nothing to trail at first").isZero();
        // Across the seam of a full turn, 30 degrees on
        drift.tick(-160, 0);
        for (int splinter = 0; splinter < Splinters.COUNT; splinter++)
            assertThat(drift.trail(splinter, 1)).isBetween(-30F, -10F);
        assertThat(drift.trail(0, 1)).isNotCloseTo(drift.trail(7, 1), within(0.5F));
        ticks(drift, -160, 0, 60);
        for (int splinter = 0; splinter < Splinters.COUNT; splinter++)
            assertThat(drift.trail(splinter, 1)).isCloseTo(0, within(0.1F));
    }

    @Test
    void noneIsLeftOnTheFaceHoweverFastTheySpin()
    {
        var drift = new SplinterDrift();
        for (int tick = 0; tick < 50; tick++)
        {
            drift.tick(tick * 90, 0);
            for (int splinter = 0; splinter < Splinters.COUNT; splinter++)
                assertThat(Math.abs(drift.trail(splinter, 0.5F))).isLessThanOrEqualTo(SplinterDrift.MOST);
        }
    }

    @Test
    void onlyTheLitOnesGlowAndTheyFadeSlowerThanTheyLight()
    {
        var drift = new SplinterDrift();
        ticks(drift, 0, 0b100, 10);
        assertThat(drift.light(2, 1)).isEqualTo(1);
        assertThat(drift.light(1, 1)).isZero();
        ticks(drift, 0, 0, 10);
        assertThat(drift.light(2, 1)).isBetween(0.05F, 0.95F);
        ticks(drift, 0, 0, 10);
        assertThat(drift.light(2, 1)).isZero();
    }
}
