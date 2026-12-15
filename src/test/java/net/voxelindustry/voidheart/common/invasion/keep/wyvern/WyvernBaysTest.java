package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WyvernBaysTest
{
    @Test
    void noneFlyBeforeTheHangarThenTwoRisingToFourWithOutposts()
    {
        assertThat(WyvernBays.due(KeepStage.CITY, 4)).isZero();
        assertThat(WyvernBays.due(KeepStage.HANGAR, 0)).isEqualTo(2);
        assertThat(WyvernBays.due(KeepStage.HANGAR, 1)).isEqualTo(2);
        assertThat(WyvernBays.due(KeepStage.HANGAR, 2)).isEqualTo(3);
        assertThat(WyvernBays.due(KeepStage.HANGAR, 4)).isEqualTo(4);
        assertThat(WyvernBays.due(KeepStage.HANGAR, 9)).isEqualTo(WyvernBalance.MOST);
    }

    @Test
    void aBayDueBeginsBuildingOnceTheHangarHasRisen()
    {
        assertThat(WyvernBays.settle(WyvernBays.NEVER, 0, 2, false, 500)).isEqualTo(WyvernBays.NEVER);
        assertThat(WyvernBays.settle(WyvernBays.NEVER, 2, 2, true, 500)).isEqualTo(WyvernBays.NEVER);
        long building = WyvernBays.settle(WyvernBays.NEVER, 1, 2, true, 500);
        assertThat(WyvernBays.isBuilding(building)).isTrue();
        assertThat(WyvernBays.settle(building, 1, 2, true, 900)).isEqualTo(building);
        assertThat(WyvernBays.settle(WyvernBays.FLYING, 1, 2, true, 900)).isEqualTo(WyvernBays.FLYING);
    }

    @Test
    void aBuildGrowsToWholeOverItsTime()
    {
        long state = WyvernBays.building(1000);
        assertThat(WyvernBays.built(state, 1000)).isZero();
        assertThat(WyvernBays.built(state, 1000 + WyvernBalance.BUILD_TICKS / 2)).isEqualTo(0.5F);
        assertThat(WyvernBays.ready(state, 1000 + WyvernBalance.BUILD_TICKS - 1)).isFalse();
        assertThat(WyvernBays.ready(state, 1000 + WyvernBalance.BUILD_TICKS)).isTrue();
        assertThat(WyvernBays.built(state, 1000 + WyvernBalance.BUILD_TICKS * 3)).isEqualTo(1);
        assertThat(WyvernBays.built(WyvernBays.FLYING, 0)).isEqualTo(1);
        assertThat(WyvernBays.built(WyvernBays.NEVER, 0)).isZero();
        // A build begun at the world's first tick is still a build
        assertThat(WyvernBays.isBuilding(WyvernBays.building(0))).isTrue();
    }

    @Test
    void aDownedWyvernIsBuiltAgainOnlyWhileItsBayIsDue()
    {
        assertThat(WyvernBays.downed(1, 2, 700)).isEqualTo(WyvernBays.building(700));
        assertThat(WyvernBays.downed(3, 2, 700)).isEqualTo(WyvernBays.NEVER);
    }
}
