package net.voxelindustry.voidheart.common.invasion.worm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BloodSprayTest
{
    @Test
    void dropsLandInTheFanEachOnItsOwnColumn()
    {
        for (long seed = 0; seed < 50; seed++)
        {
            float yaw = seed * 37 % 360;
            var landings = BloodSpray.landings(yaw, seed);
            assertThat(landings).isNotEmpty();
            assertThat(landings.stream().map(l -> l[0] + "," + l[1]).distinct().count()).isEqualTo(landings.size());
            for (var landing : landings)
            {
                assertThat(Math.hypot(landing[0], landing[1])).isLessThanOrEqualTo(JormungandrBalance.SPRAY_REACH + 1);
                assertThat(BloodSpray.covers(landing[0], 0, landing[1], yaw)).as("seed %d at %d,%d", seed, landing[0], landing[1]).isTrue();
            }
        }
    }

    @Test
    void itCoversWhatIsBeforeItNotBehind()
    {
        // Opening south, as Minecraft counts yaw 0
        assertThat(BloodSpray.covers(0, 0, 4, 0)).isTrue();
        assertThat(BloodSpray.covers(1.5, 1, 4, 0)).isTrue();
        assertThat(BloodSpray.covers(0, 0, -4, 0)).isFalse();
        assertThat(BloodSpray.covers(4, 0, 0, 0)).isFalse();
        assertThat(BloodSpray.covers(0, 0, JormungandrBalance.SPRAY_REACH + 1, 0)).isFalse();
        // Right by the burst it catches whoever stands there
        assertThat(BloodSpray.covers(0.5, 0, -0.5, 0)).isTrue();
    }
}
