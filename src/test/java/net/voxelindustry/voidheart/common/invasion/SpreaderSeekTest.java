package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpreaderSeekTest
{
    @Test
    void itSeeksPastItsBreachsReach()
    {
        double reach = InvasionBalance.REACH_LAST;
        for (double share = 0; share <= 1; share += 0.25)
        {
            var spot = SpreaderSeek.spot(100, -50, reach, 1.3, share);
            double distance = Math.hypot(spot[0] - 100, spot[1] + 50);
            assertThat(distance).isBetween(reach + InvasionBalance.SPREADER_SEEK_MIN - 1e-6, reach + InvasionBalance.SPREADER_SEEK_MAX + 1e-6);
            assertThat(SpreaderSeek.untainted(spot[0], spot[1], List.<double[]> of(new double[] { 100, -50, reach }), List.of())).isTrue();
        }
    }

    @Test
    void landInABreachsReachOrNearAnotherNexusIsTainted()
    {
        List<double[]> breaches = List.of(new double[] { 0, 0, 48 });
        assertThat(SpreaderSeek.untainted(30, 0, breaches, List.of())).isFalse();
        assertThat(SpreaderSeek.untainted(80, 0, breaches, List.of())).isTrue();
        List<double[]> nexuses = List.of(new double[] { 100, 0 });
        assertThat(SpreaderSeek.untainted(100 + InvasionBalance.NEXUS_RADIUS * 2 - 1, 0, List.of(), nexuses)).isFalse();
        assertThat(SpreaderSeek.untainted(100 + InvasionBalance.NEXUS_RADIUS * 2 + 1, 0, List.of(), nexuses)).isTrue();
    }
}
