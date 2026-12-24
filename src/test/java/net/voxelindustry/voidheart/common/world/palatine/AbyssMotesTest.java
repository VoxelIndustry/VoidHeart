package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AbyssMotesTest
{
    @Test
    void motesGatherOverTheAbyssAndThinUpward()
    {
        assertThat(AbyssMotes.share(Palatine.MIN_Y)).isEqualTo(AbyssMotes.OVER_ABYSS);
        assertThat(AbyssMotes.share(Palatine.ABYSS_TOP)).isEqualTo(AbyssMotes.OVER_ABYSS);
        assertThat(AbyssMotes.share(0)).isCloseTo(AbyssMotes.AT_ARRIVAL, within(1e-9));
        assertThat(AbyssMotes.share(Palatine.MAX_Y)).isCloseTo(AbyssMotes.AT_TOP, within(1e-9));
        double last = Double.MAX_VALUE;
        for (int y = Palatine.MIN_Y - 64; y <= Palatine.MAX_Y + 64; y++)
        {
            double share = AbyssMotes.share(y);
            assertThat(share).as("the share at %s", y).isGreaterThan(0).isLessThanOrEqualTo(1).isLessThanOrEqualTo(last);
            assertThat(last == Double.MAX_VALUE || last - share < 0.01).as("the share runs on smoothly at %s", y).isTrue();
            last = share;
        }
    }

    @Test
    void theBreathBrightensThem()
    {
        assertThat(AbyssMotes.brightness(0)).isEqualTo(1);
        assertThat(AbyssMotes.brightness(1)).isGreaterThan(AbyssMotes.brightness(0.5)).isGreaterThan(1);
    }
}
