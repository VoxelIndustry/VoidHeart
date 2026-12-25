package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SocketWakeTest
{
    @Test
    void kindlingRunsOutFromTheBearer()
    {
        assertThat(SocketWake.reached(0, 0)).isTrue();
        assertThat(SocketWake.reached(0, 6)).isFalse();
        assertThat(SocketWake.reached(0.5, 6)).isTrue();
        assertThat(SocketWake.reached(1, SocketWake.REACH)).isFalse();
        assertThat(SocketWake.reached(SocketWake.REACH / SocketWake.RIPPLE, SocketWake.REACH)).isTrue();
        assertThat(SocketWake.reached(1000, SocketWake.REACH + 0.1)).isFalse();
    }

    @Test
    void nearestKindleBrightest()
    {
        assertThat(SocketWake.brightness(0)).isEqualTo(1);
        assertThat(SocketWake.brightness(SocketWake.NEAR)).isEqualTo(1);
        assertThat(SocketWake.brightness(SocketWake.REACH)).isEqualTo(SocketWake.FARTHEST);
        assertThat(SocketWake.brightness(SocketWake.REACH + 1)).isZero();
        double last = 1;
        for (double distance = 0; distance <= SocketWake.REACH; distance += 0.5)
        {
            double brightness = SocketWake.brightness(distance);
            assertThat(brightness).as("at %s", distance).isLessThanOrEqualTo(last).isGreaterThanOrEqualTo(SocketWake.FARTHEST);
            last = brightness;
        }
        // Even the farthest kindles far enough to chime
        assertThat(SocketWake.FARTHEST).isGreaterThan(SocketWake.KINDLED);
    }

    @Test
    void kindlesQuicklyAndDimsSlowly()
    {
        double light = 0;
        int rising = 0;
        while (light < 1)
        {
            light = SocketWake.step(light, 1, 0.05);
            rising++;
        }
        int falling = 0;
        while (light > 0)
        {
            light = SocketWake.step(light, 0, 0.05);
            falling++;
        }
        assertThat(rising * 0.05).isCloseTo(SocketWake.RISE, org.assertj.core.api.Assertions.within(0.06));
        assertThat(falling * 0.05).isCloseTo(SocketWake.FALL, org.assertj.core.api.Assertions.within(0.06));
        // Never past what it is drawn toward
        assertThat(SocketWake.step(0.5, 0.6, 1)).isEqualTo(0.6);
        assertThat(SocketWake.step(0.5, 0.4, 1)).isEqualTo(0.4);
    }

    @Test
    void chimesOnceAsItKindles()
    {
        assertThat(SocketWake.kindled(0, SocketWake.KINDLED)).isTrue();
        assertThat(SocketWake.kindled(SocketWake.KINDLED, 1)).isFalse();
        assertThat(SocketWake.kindled(1, 0.5)).isFalse();
        assertThat(SocketWake.kindled(0, SocketWake.KINDLED / 2)).isFalse();
    }

    @Test
    void shimmerWaversALittle()
    {
        double least = 1;
        double most = 0;
        for (double seconds = 0; seconds < SocketWake.SHIMMER_PERIOD * 5; seconds += 0.05)
        {
            double shimmer = SocketWake.shimmer(seconds, 1234);
            least = Math.min(least, shimmer);
            most = Math.max(most, shimmer);
        }
        assertThat(most).isLessThanOrEqualTo(1);
        assertThat(least).isGreaterThanOrEqualTo(1 - SocketWake.SHIMMER - 1e-9);
        assertThat(most - least).isGreaterThan(SocketWake.SHIMMER / 2);
        assertThat(SocketWake.shimmer(1, 1)).isNotEqualTo(SocketWake.shimmer(1, 40000));
    }
}
