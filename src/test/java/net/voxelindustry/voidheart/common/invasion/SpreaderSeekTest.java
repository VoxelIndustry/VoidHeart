package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SpreaderSeekTest
{
    @Test
    void itSeeksPastItsBreachsReach()
    {
        double reach = InvasionBalance.REACH_LAST;
        for (double share = 0; share <= 1; share += 0.25)
        {
            var spot = SpreaderSeek.spot(100, -50, reach, 0, 1.3, share);
            double distance = Math.hypot(spot[0] - 100, spot[1] + 50);
            assertThat(distance).isBetween(reach + InvasionBalance.SPREADER_SEEK_MIN - 1e-6, reach + InvasionBalance.SPREADER_SEEK_MAX + 1e-6);
            assertThat(SpreaderSeek.untainted(spot[0], spot[1], List.<double[]> of(new double[] { 100, -50, reach }), List.of())).isTrue();
        }
    }

    @Test
    void theRingWidensAsItFills()
    {
        double reach = InvasionBalance.REACH_LAST;
        for (int planted = 0; planted <= 12; planted++)
        {
            var farthest = SpreaderSeek.spot(0, 0, reach, planted, 0, 1);
            assertThat(farthest[0]).isEqualTo(reach + InvasionBalance.SPREADER_SEEK_MAX + InvasionBalance.SPREADER_SEEK_WIDEN * planted, within(1e-6));
            assertThat(SpreaderSeek.spot(0, 0, reach, planted, 0, 0)[0]).isEqualTo(reach + InvasionBalance.SPREADER_SEEK_MIN, within(1e-6));
        }
    }

    @Test
    void aFilledRingStillHasRoomFurtherOut()
    {
        // Packs nexuses greedily through the first band until none fits, then checks the band widened by them holds another
        double reach = InvasionBalance.REACH_LAST;
        List<double[]> breaches = List.<double[]> of(new double[] { 0, 0, reach });
        var nexuses = new java.util.ArrayList<double[]>();
        var random = new java.util.Random(7);
        for (int i = 0; i < 20000; i++)
        {
            var spot = SpreaderSeek.spot(0, 0, reach, 0, random.nextDouble() * Math.PI * 2, random.nextDouble());
            if (SpreaderSeek.untainted(spot[0], spot[1], breaches, nexuses))
                nexuses.add(spot);
        }
        int full = nexuses.size();
        int found = 0;
        for (int i = 0; i < 2000; i++)
        {
            var spot = SpreaderSeek.spot(0, 0, reach, full, random.nextDouble() * Math.PI * 2, random.nextDouble());
            if (SpreaderSeek.untainted(spot[0], spot[1], breaches, nexuses))
                found++;
        }
        assertThat(found).as("spots free once %d nexuses filled the first band", full).isGreaterThan(200);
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
