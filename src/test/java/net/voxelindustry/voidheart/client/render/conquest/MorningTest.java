package net.voxelindustry.voidheart.client.render.conquest;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MorningTest
{
    private static final float[] SPOT = { 40, 3, 25 };

    private static Morning after(int ticks, boolean stands)
    {
        var morning = new Morning();
        morning.tick(null, false, false);
        for (int tick = 0; tick < ticks; tick++)
            morning.tick(SPOT, stands, true);
        return morning;
    }

    @Test
    void itBreaksOverASecondOrTwoAndIsToldOnce()
    {
        var morning = after(1, false);
        assertThat(morning.turned()).isTrue();
        assertThat(morning.light(1)).isLessThan(0.05F);

        morning.tick(SPOT, false, true);
        assertThat(morning.turned()).isFalse();
        assertThat(after((int) Morning.BREAKS + 1, false).light(1)).isCloseTo(1, within(0.001F));
    }

    @Test
    void whatWasAlreadyThereIsNotPlayedOver()
    {
        var morning = new Morning();
        morning.tick(SPOT, false, false);

        assertThat(morning.turned()).isFalse();
        assertThat(morning.light(0.5F)).isEqualTo(1);
        assertThat(morning.x(0)).isEqualTo(SPOT[0]);
    }

    @Test
    void itWidensWhereItsChampionStands()
    {
        assertThat(after(200, false).reach(1)).isEqualTo(Morning.MARCHING);
        assertThat(after(400, true).reach(1)).isEqualTo(Morning.STANDING);
        assertThat(after(400, true).over(SPOT[0] + 10, SPOT[2], 1)).isEqualTo(1);
        assertThat(after(400, true).over(SPOT[0] + 16, SPOT[2], 1)).isZero();
    }

    @Test
    void itGoesOutWhereTheyFell()
    {
        var morning = after(100, true);
        morning.tick(null, false, true);
        assertThat(morning.turned()).isTrue();
        assertThat(morning.x(1)).isEqualTo(SPOT[0]);
        float reach = morning.reach(1);
        for (int tick = 0; tick < Morning.GOES_OUT; tick++)
        {
            morning.tick(null, false, true);
            assertThat(morning.reach(1)).isLessThanOrEqualTo(reach);
            assertThat(morning.light(1)).isBetween(0F, 1F);
            reach = morning.reach(1);
        }

        assertThat(morning.light(1)).isZero();
        assertThat(morning.over(SPOT[0], SPOT[2], 1)).isZero();
    }
}
