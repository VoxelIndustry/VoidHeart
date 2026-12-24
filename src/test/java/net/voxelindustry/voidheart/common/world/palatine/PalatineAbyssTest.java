package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PalatineAbyssTest
{
    @Test
    void sinksFromTheAbyssTopToTheFloor()
    {
        assertThat(PalatineAbyss.sunk(Palatine.MAX_Y)).isZero();
        assertThat(PalatineAbyss.sunk(Palatine.ABYSS_TOP)).isZero();
        assertThat(PalatineAbyss.sunk(Palatine.MIN_Y)).isEqualTo(1);
        assertThat(PalatineAbyss.sunk(Palatine.MIN_Y - 100)).isEqualTo(1);
        assertThat(PalatineAbyss.sunk((Palatine.ABYSS_TOP + Palatine.MIN_Y) / 2.0)).isCloseTo(0.5, within(1e-9));

        double last = 0;
        for (int y = Palatine.ABYSS_TOP; y >= Palatine.MIN_Y; y--)
        {
            double sunk = PalatineAbyss.sunk(y);
            assertThat(sunk).as("sunk at %d", y).isGreaterThanOrEqualTo(last);
            last = sunk;
        }
    }

    @Test
    void fogClosesInWithoutEverOpening()
    {
        assertThat(PalatineAbyss.fog(640, PalatineAbyss.FLOOR_FOG_END, 0)).isEqualTo(640);
        assertThat(PalatineAbyss.fog(640, PalatineAbyss.FLOOR_FOG_END, 1)).isEqualTo(PalatineAbyss.FLOOR_FOG_END);
        assertThat(PalatineAbyss.fog(640, PalatineAbyss.FLOOR_FOG_END, 0.5)).isEqualTo(330);
        // A fog already nearer than the floor's, such as blindness, is never pushed back out
        assertThat(PalatineAbyss.fog(8, PalatineAbyss.FLOOR_FOG_END, 0.5)).isEqualTo(8);
    }

    @Test
    void horizonIsSwallowedBeforeTheLand()
    {
        assertThat(PalatineAbyss.horizonMurk(0)).isZero();
        assertThat(PalatineAbyss.horizonMurk(PalatineAbyss.HORIZON_SWALLOWED)).isEqualTo(1);
        assertThat(PalatineAbyss.horizonMurk(1)).isEqualTo(1);
        assertThat(PalatineAbyss.horizonMurk(PalatineAbyss.HORIZON_SWALLOWED / 2)).isBetween(0.4F, 0.6F);
        assertThat(PalatineAbyss.fog(640, PalatineAbyss.FLOOR_FOG_END, PalatineAbyss.HORIZON_SWALLOWED)).isGreaterThan(PalatineAbyss.FLOOR_FOG_END * 10);
    }

    @Test
    void swallowsOnlyPastTheFloor()
    {
        assertThat(PalatineAbyss.swallows(Palatine.MIN_Y)).isFalse();
        assertThat(PalatineAbyss.swallows(Palatine.MIN_Y - 0.01)).isTrue();
        assertThat(PalatineAbyss.swallows(Palatine.ABYSS_TOP)).isFalse();
    }
}
