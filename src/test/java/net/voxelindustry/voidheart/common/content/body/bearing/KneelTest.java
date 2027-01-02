package net.voxelindustry.voidheart.common.content.body.bearing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class KneelTest
{
    private static final long NOW = 9_000_000;

    @Test
    void kneesGoDownBeforeTheHeadBows()
    {
        var kneel = Kneel.down(NOW);
        assertThat(kneel.knees(NOW - 5)).isZero();
        assertThat(kneel.knees(NOW + 6.5)).isGreaterThan(0.5F);
        assertThat(kneel.bows(NOW + 6.5)).isZero();
        assertThat(kneel.knees(NOW + Kneel.FALLS)).isEqualTo(1);
        assertThat(kneel.bows(NOW + Kneel.BOWS)).isEqualTo(1);
        assertThat(kneel.over(NOW + 100_000)).isFalse();
    }

    @Test
    void theHeadComesUpFirstAndThenItStands()
    {
        var kneel = Kneel.down(NOW).up(NOW + 50);
        assertThat(kneel.knees(NOW + 50)).isEqualTo(1);
        assertThat(kneel.bows(NOW + 50)).isEqualTo(1);
        for (long tick = NOW + 51; tick < NOW + 50 + Kneel.RISES; tick++)
            assertThat(kneel.bows(tick)).isLessThanOrEqualTo(kneel.knees(tick));
        assertThat(kneel.over(NOW + 50 + Kneel.RISES - 1)).isFalse();
        assertThat(kneel.over(NOW + 50 + Kneel.RISES)).isTrue();
        assertThat(kneel.knees(NOW + 50 + Kneel.RISES)).isZero();
    }

    @Test
    void oneStoppedHalfwayDownGetsUpFromThere()
    {
        var down = Kneel.down(NOW);
        var up = down.up(NOW + 5);
        assertThat(up.knees(NOW + 5)).isCloseTo(down.knees(NOW + 5), within(1e-4F));
        assertThat(up.up(NOW + 9)).as("already rising").isSameAs(up);
    }
}
