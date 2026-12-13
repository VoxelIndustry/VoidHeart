package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HarvestStageTest
{
    private static final int RIBS = InvasionBalance.RIBS;

    @Test
    void theRibcageComesFirstWhateverTheMass()
    {
        assertThat(HarvestStage.of(0, RIBS, 0)).isEqualTo(HarvestStage.RIBCAGE);
        assertThat(HarvestStage.of(RIBS - 1, RIBS, 100_000)).isEqualTo(HarvestStage.RIBCAGE);
    }

    @Test
    void theLastRibStartsTheGathering()
    {
        assertThat(HarvestStage.of(RIBS, RIBS, InvasionBalance.RIB_MASS[RIBS - 1])).isEqualTo(HarvestStage.GATHERING);
    }

    @Test
    void aScarredBreachGathersOnceItsFewerRibsStand()
    {
        assertThat(HarvestStage.of(3, 3, 500)).isEqualTo(HarvestStage.GATHERING);
        assertThat(HarvestStage.of(2, 3, 500)).isEqualTo(HarvestStage.RIBCAGE);
        // A bad saved cap still asks for one rib
        assertThat(HarvestStage.of(0, 0, 500)).isEqualTo(HarvestStage.RIBCAGE);
    }

    @Test
    void laterStagesGoByMassInOrder()
    {
        assertThat(HarvestStage.of(RIBS, RIBS, InvasionBalance.CALL_MASS - 0.1)).isEqualTo(HarvestStage.GATHERING);
        assertThat(HarvestStage.of(RIBS, RIBS, InvasionBalance.CALL_MASS)).isEqualTo(HarvestStage.CALL);
        assertThat(HarvestStage.of(RIBS, RIBS, InvasionBalance.DESCENT_MASS)).isEqualTo(HarvestStage.DESCENT);
        assertThat(HarvestStage.of(RIBS, RIBS, InvasionBalance.HARVEST_MASS)).isEqualTo(HarvestStage.HARVEST);
        assertThat(HarvestStage.of(RIBS, RIBS, Double.MAX_VALUE)).isEqualTo(HarvestStage.HARVEST);
        assertThat(InvasionBalance.RIB_MASS[RIBS - 1]).isLessThan(InvasionBalance.CALL_MASS);
        assertThat(InvasionBalance.CALL_MASS).isLessThan(InvasionBalance.DESCENT_MASS);
        assertThat(InvasionBalance.DESCENT_MASS).isLessThan(InvasionBalance.HARVEST_MASS);
    }

    @Test
    void badMassNeverSkipsAhead()
    {
        assertThat(HarvestStage.of(RIBS, RIBS, Double.NaN)).isEqualTo(HarvestStage.GATHERING);
        assertThat(HarvestStage.GATHERING.massToNext(Double.NaN)).isEqualTo(InvasionBalance.CALL_MASS);
    }

    @Test
    void massToNextCountsDownToTheFollowingStage()
    {
        assertThat(HarvestStage.GATHERING.massToNext(1000)).isEqualTo(InvasionBalance.CALL_MASS - 1000);
        assertThat(HarvestStage.CALL.massToNext(InvasionBalance.CALL_MASS)).isEqualTo(InvasionBalance.DESCENT_MASS - InvasionBalance.CALL_MASS);
        assertThat(HarvestStage.DESCENT.massToNext(InvasionBalance.HARVEST_MASS + 5)).isZero();
        assertThat(HarvestStage.RIBCAGE.massToNext(0)).isZero();
        assertThat(HarvestStage.HARVEST.massToNext(1e9)).isZero();
    }

    @Test
    void unloadedTheHarvestTakesAboutADayAndAHalf()
    {
        double hours = InvasionBalance.HARVEST_MASS / InvasionBalance.UNLOADED_MASS_PER_MINUTE / 60;
        assertThat(hours).isBetween(24D, 48D);
    }

    @Test
    void ordinalsRoundTripAndBadOnesFallBack()
    {
        for (var stage : HarvestStage.values())
            assertThat(HarvestStage.byOrdinal(stage.ordinal())).isEqualTo(stage);
        assertThat(HarvestStage.byOrdinal(-1)).isEqualTo(HarvestStage.RIBCAGE);
        assertThat(HarvestStage.byOrdinal(99)).isEqualTo(HarvestStage.RIBCAGE);
        assertThat(HarvestStage.HARVEST.atLeast(HarvestStage.CALL)).isTrue();
        assertThat(HarvestStage.GATHERING.atLeast(HarvestStage.CALL)).isFalse();
    }
}
