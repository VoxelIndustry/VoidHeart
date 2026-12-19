package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UnderwayLineChartTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L };

    @Test
    void aMapInAHubsSectorShowsItsHubAtelierAndWhereItHangs()
    {
        for (long seed : SEEDS)
        {
            var site = AtelierSite.ofRegion(seed, 0, 0);
            for (var station : UnderwayWayfinding.stations(seed, site.hub()).keySet())
            {
                var chart = UnderwayLineChart.of(seed, station);
                assertThat(chart.size()).isBetween(3, UnderwayLineChart.MOST);
                int here = chart.here();
                assertThat(new DistrictPos(chart.minX() + here % chart.size(), chart.minZ() + here / chart.size())).isEqualTo(station);
                assertThat(chart.cells()[here]).isIn(UnderwayLineChart.KIND_STATION, UnderwayLineChart.KIND_HUB);
                int hub = (site.hub().z() - chart.minZ()) * chart.size() + site.hub().x() - chart.minX();
                assertThat(chart.cells()[hub]).isEqualTo(UnderwayLineChart.KIND_HUB);
                assertThat(chart.atelier()).isEqualTo((site.district().z() - chart.minZ()) * chart.size() + site.district().x() - chart.minX());
            }
        }
    }

    @Test
    void aMapInAPostShowsThePostAsOneOfItsSector()
    {
        for (long seed : SEEDS)
        {
            var hub = AtelierSite.ofRegion(seed, 0, 0).hub();
            for (var post : UnderwayWayfinding.posts(seed, UnderwayWayfinding.stations(seed, hub)))
            {
                var chart = UnderwayLineChart.of(seed, post);
                assertThat(UnderwayLineChart.isPost(chart.cells()[chart.here()])).isTrue();
                assertThat(chart.cells()[chart.here()] - UnderwayLineChart.KIND_POST).isEqualTo(UnderwayNetwork.galleryDirection(seed, post));
            }
        }
    }
}
