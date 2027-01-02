package net.voxelindustry.voidheart.common.content.body.shedskin;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShedTest
{
    private static final long NOW = 90_000;

    @Test
    void aSkinStandsItsTimeAndWarnsOnce()
    {
        var shed = new Shed(7, NOW);
        assertThat(shed.out()).isTrue();
        assertThat(shed.settles(NOW)).isFalse();
        int warnings = 0;
        for (long tick = NOW; tick < NOW + Shed.LASTS; tick++)
        {
            assertThat(shed.spent(tick)).isFalse();
            if (shed.warns(tick))
                warnings++;
        }
        assertThat(warnings).isEqualTo(1);
        assertThat(shed.spent(NOW + Shed.LASTS)).isTrue();
    }

    @Test
    void theNextOneSettlesFirst()
    {
        var shed = Shed.settling(NOW);
        assertThat(shed.out()).isFalse();
        assertThat(shed.settles(NOW + Shed.SETTLES - 1)).isTrue();
        assertThat(shed.settles(NOW + Shed.SETTLES)).isFalse();
        assertThat(shed.spent(NOW + Shed.LASTS)).isFalse();
        assertThat(shed.warns(NOW + Shed.LASTS - Shed.WARNS)).isFalse();
    }
}
