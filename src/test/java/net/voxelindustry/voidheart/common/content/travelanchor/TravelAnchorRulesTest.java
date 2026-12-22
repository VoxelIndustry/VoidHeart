package net.voxelindustry.voidheart.common.content.travelanchor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TravelAnchorRulesTest
{
    private static double[] at(double x, double z)
    {
        return new double[] { x, 64, z };
    }

    @Test
    void beside_givenNoPlaces_thenNothingHeld()
    {
        assertThat(TravelAnchorRules.beside(List.of())).isEqualTo(-1);
    }

    @Test
    void beside_givenOnePlace_thenItIsHeld()
    {
        assertThat(TravelAnchorRules.beside(List.<double[]> of(at(0, 0)))).isZero();
    }

    @Test
    void beside_givenAWalkIntoAPortal_thenTheLatestStepClearOfItIsHeld()
    {
        var trail = List.of(at(-5, 0), at(-4, 0), at(-3, 0), at(-2, 0), at(-1, 0), at(-0.4, 0), at(0, 0));
        assertThat(TravelAnchorRules.beside(trail)).isEqualTo(3);
    }

    @Test
    void beside_givenAWaitInsideThePortal_thenTheStepBeforeItIsHeld()
    {
        var trail = List.of(at(0, -3), at(0, -2), at(0, -0.2), at(0.1, 0), at(0, 0.1), at(0, 0));
        assertThat(TravelAnchorRules.beside(trail)).isEqualTo(1);
    }

    @Test
    void beside_givenOnlyHeightChanging_thenTheOldestIsHeld()
    {
        var trail = List.of(new double[] { 0, 80, 0 }, new double[] { 0, 70, 0 }, new double[] { 0, 64, 0 });
        assertThat(TravelAnchorRules.beside(trail)).isZero();
    }

    @Test
    void leapt_onlyWhenCarriedFurtherThanAnyoneMovesInATick()
    {
        assertThat(TravelAnchorRules.leapt(at(0, 0), at(4, 0))).isFalse();
        assertThat(TravelAnchorRules.leapt(at(0, 0), at(100, 0))).isTrue();
        assertThat(TravelAnchorRules.leapt(new double[] { 0, 64, 0 }, new double[] { 0, 200, 0 })).isTrue();
    }

    @Test
    void drawing_runsFromNothingToWholeOverTheOpening()
    {
        assertThat(TravelAnchorRules.drawing(0)).isZero();
        assertThat(TravelAnchorRules.drawing(TravelAnchorRules.OPENING_TICKS / 2)).isEqualTo(0.5F);
        assertThat(TravelAnchorRules.drawing(TravelAnchorRules.OPENING_TICKS * 2)).isEqualTo(1F);
    }
}
