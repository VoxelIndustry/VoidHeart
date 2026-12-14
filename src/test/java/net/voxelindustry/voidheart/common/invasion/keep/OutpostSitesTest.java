package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutpostSitesTest
{
    @Test
    void outpostsAreDueFromTheHangarWhileFewStand()
    {
        assertThat(OutpostSites.due(KeepStage.CITY, 500, 0, 0)).isFalse();
        assertThat(OutpostSites.due(KeepStage.HANGAR, KeepBalance.HANGAR_MINUTES, 0, 0)).isTrue();
        assertThat(OutpostSites.due(KeepStage.HANGAR, 240, 250, 1)).isFalse();
        assertThat(OutpostSites.due(KeepStage.HANGAR, 260, 250, 1)).isTrue();
        assertThat(OutpostSites.due(KeepStage.HANGAR, 900, 0, KeepBalance.OUTPOST_MOST)).isFalse();
    }

    @Test
    void outpostsStandARingsWalkOutAndWellRoundFromOneAnother()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            List<int[]> standing = new ArrayList<>();
            for (int planted = 0; planted < KeepBalance.OUTPOST_MOST; planted++)
            {
                int[] site = OutpostSites.site(seed, KeepBalance.HANGAR_MINUTES + planted * KeepBalance.OUTPOST_EVERY, standing);
                double distance = Math.hypot(site[0], site[1]);
                assertThat(distance).isBetween(KeepBalance.OUTPOST_NEAR - 1D, KeepBalance.OUTPOST_FAR + 1D);
                for (int[] other : standing)
                    assertThat(angle(site, other)).as("seed %d, outpost %d", seed, planted).isGreaterThan(40);
                standing.add(site);
            }
        }
    }

    @Test
    void anOutpostsGateFacesItsKeep()
    {
        for (int degrees = 0; degrees < 360; degrees += 7)
        {
            int dx = (int) Math.round(Math.cos(Math.toRadians(degrees)) * 120);
            int dz = (int) Math.round(Math.sin(Math.toRadians(degrees)) * 120);
            var plan = KeepPlan.outpost(KeepPlan.seedTurned(degrees * 31L, OutpostSites.facing(dx, dz)));
            int[] gate = plan.outpostGate();
            // From the outpost, the gate lies toward the keep
            assertThat(gate[0] * -dx + gate[2] * -dz).as("at %d degrees", degrees).isPositive();
        }
    }

    @Test
    void anOutpostsIdNamesItsKeepAndSlot()
    {
        long node = (0xABCDEFL << 36) | (0x123456L << 12) | 0x7;
        for (int slot = 0; slot < KeepBreach.SLOTS; slot++)
        {
            var outpost = new KeepBreach(KeepBreach.outpostId(node, slot), 0, 0, 0, 0, 0, 0);
            assertThat(outpost.isOutpost()).isTrue();
            assertThat(outpost.keepNode()).isEqualTo(node);
            assertThat(outpost.slot()).isEqualTo(slot);
            assertThat(outpost.node()).isPositive();
        }
        var keep = new KeepBreach(node, 0, 0, 0, 0, 0, 0);
        assertThat(keep.isOutpost()).isFalse();
        assertThat(keep.keepNode()).isEqualTo(node);
        assertThat(keep.slot()).isEqualTo(-1);
    }

    private static double angle(int[] a, int[] b)
    {
        double turn = Math.toDegrees(Math.abs(Math.atan2(a[1], a[0]) - Math.atan2(b[1], b[0])));
        return Math.min(turn, 360 - turn);
    }
}
