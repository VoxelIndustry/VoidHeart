package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CapillarySitesTest
{
    @Test
    void aFewTowersRiseOverEachInfestationAndAlongItsArtery()
    {
        var artery = ArteryPath.plan(200, 0, 0, 0, 48, 3);
        var sites = CapillarySites.of(200, 0, artery);
        long alongArtery = artery.size() / CapillarySites.ARTERY_EVERY;
        assertThat(sites.size()).isBetween((int) (CapillarySites.TOWERS_MIN + alongArtery - 1), (int) (CapillarySites.TOWERS_MAX + alongArtery + 1));
        for (var site : sites)
        {
            assertThat(site.height()).isBetween(CapillarySites.HEIGHT_MIN, CapillarySites.HEIGHT_MAX);
            assertThat(site.x() != 200 || site.z() != 0).as("never on the nexus").isTrue();
        }
    }

    @Test
    void theInfestationsTowersStandWithinIt()
    {
        for (int nexus = 0; nexus < 40; nexus++)
            for (var site : CapillarySites.of(nexus * 37, -nexus * 11, java.util.List.of()))
            {
                double distance = Math.hypot(site.x() - nexus * 37, site.z() + nexus * 11);
                assertThat(distance).isBetween(InvasionBalance.NEXUS_RADIUS * 0.2, InvasionBalance.NEXUS_RADIUS * 0.85);
            }
    }

    @Test
    void theSameNexusRaisesTheSameTowers()
    {
        assertThat(CapillarySites.of(90, 40, java.util.List.of())).isEqualTo(CapillarySites.of(90, 40, java.util.List.of()));
        assertThat(CapillarySites.of(90, 40, java.util.List.of())).isNotEqualTo(CapillarySites.of(91, 40, java.util.List.of()));
    }
}
