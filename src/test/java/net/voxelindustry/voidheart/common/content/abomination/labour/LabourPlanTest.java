package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.voxelindustry.voidheart.common.content.abomination.labour.LabourPlan.Choice;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourPlan.Chore;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourPlan.Offer;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourPlan.Situation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LabourPlanTest
{
    private static Situation situation(boolean carrying, boolean full, boolean depot, boolean arms, Offer... offers)
    {
        return new Situation(carrying, full, depot, arms, List.of(offers));
    }

    private static Offer supply(Chore chore, int id, double distance, boolean carried, boolean stocked)
    {
        return new Offer(chore, id, distance, carried, stocked, true);
    }

    private static Offer taking(Chore chore, int id, double distance, boolean fits)
    {
        return new Offer(chore, id, distance, false, false, fits);
    }

    @Test
    void choose_givenNothing_thenIdles()
    {
        assertThat(LabourPlan.choose(situation(false, false, true, true))).isEqualTo(Choice.IDLE);
    }

    @Test
    void choose_givenFullWithDepot_thenDepositsBeforeAnything()
    {
        var choice = LabourPlan.choose(situation(true, true, true, true, taking(Chore.COLLECT, 0, 1, true), Offer.of(Chore.REAP, 1, 1)));

        assertThat(choice).isEqualTo(Choice.DEPOSIT);
    }

    @Test
    void choose_givenFurnaceOutputAndCrops_thenCollectsFirst()
    {
        var choice = LabourPlan.choose(situation(false, false, true, true, Offer.of(Chore.REAP, 0, 1), taking(Chore.COLLECT, 1, 9, true)));

        assertThat(choice).isEqualTo(new Choice(Chore.COLLECT, 1));
    }

    @Test
    void choose_givenOutputThatDoesNotFit_thenDepositsToMakeRoom()
    {
        var choice = LabourPlan.choose(situation(true, false, true, true, taking(Chore.COLLECT, 0, 1, false), Offer.of(Chore.REAP, 1, 1)));

        assertThat(choice).isEqualTo(Choice.DEPOSIT);
    }

    @Test
    void choose_givenFeedItCarries_thenFeedsWithoutFetching()
    {
        var choice = LabourPlan.choose(situation(true, false, true, true, supply(Chore.FEED, 0, 2, false, true), supply(Chore.FEED, 1, 8, true, true)));

        assertThat(choice).isEqualTo(new Choice(Chore.FEED, 1));
    }

    @Test
    void choose_givenFeedOnlyInDepot_thenFetchesForNearest()
    {
        var choice = LabourPlan.choose(situation(false, false, true, true, supply(Chore.FEED, 0, 8, false, true), supply(Chore.FEED, 1, 2, false, true),
                supply(Chore.FEED, 2, 1, false, false)));

        assertThat(choice).isEqualTo(new Choice(Chore.FETCH, 1));
    }

    @Test
    void choose_givenFeedNowhere_thenGoesOnToReap()
    {
        var choice = LabourPlan.choose(situation(false, false, true, true, supply(Chore.FEED, 0, 1, false, false), Offer.of(Chore.REAP, 1, 5)));

        assertThat(choice).isEqualTo(new Choice(Chore.REAP, 1));
    }

    @Test
    void choose_givenCropsAndTree_thenReapsNearestCropFirst()
    {
        var choice = LabourPlan.choose(situation(false, false, true, true, Offer.of(Chore.FELL, 0, 1), Offer.of(Chore.REAP, 1, 6),
                Offer.of(Chore.REAP, 2, 3)));

        assertThat(choice).isEqualTo(new Choice(Chore.REAP, 2));
    }

    @Test
    void choose_givenNoArms_thenOnlyHauls()
    {
        var choice = LabourPlan.choose(situation(false, false, true, false, Offer.of(Chore.REAP, 0, 1), Offer.of(Chore.FELL, 1, 1),
                taking(Chore.COLLECT, 2, 1, true), supply(Chore.FEED, 3, 1, true, true), supply(Chore.PLANT, 4, 1, true, true),
                taking(Chore.PICK_UP, 5, 9, true)));

        assertThat(choice).isEqualTo(new Choice(Chore.PICK_UP, 5));
    }

    @Test
    void choose_givenStumpAndSaplingInDepot_thenFetchesItBeforeLooseItems()
    {
        var choice = LabourPlan.choose(situation(false, false, true, true, supply(Chore.PLANT, 0, 4, false, true), taking(Chore.PICK_UP, 1, 1, true)));

        assertThat(choice).isEqualTo(new Choice(Chore.FETCH, 0));
    }

    @Test
    void choose_givenSaplingCarriedAndNoDepot_thenStillPlants()
    {
        var choice = LabourPlan.choose(situation(true, false, false, true, supply(Chore.PLANT, 0, 4, true, false)));

        assertThat(choice).isEqualTo(new Choice(Chore.PLANT, 0));
    }

    @Test
    void choose_givenNoDepot_thenReapsAndNeverHaulsOrTends()
    {
        var choice = LabourPlan.choose(situation(true, false, false, true, taking(Chore.COLLECT, 0, 1, true), taking(Chore.PICK_UP, 1, 1, true),
                Offer.of(Chore.REAP, 2, 9)));

        assertThat(choice).isEqualTo(new Choice(Chore.REAP, 2));
        assertThat(LabourPlan.choose(situation(true, false, false, true, taking(Chore.PICK_UP, 1, 1, true)))).isEqualTo(Choice.IDLE);
    }

    @Test
    void choose_givenFullWithoutDepot_thenStopsGathering()
    {
        var choice = LabourPlan.choose(situation(true, true, false, true, Offer.of(Chore.REAP, 0, 1), Offer.of(Chore.FELL, 1, 1)));

        assertThat(choice).isEqualTo(Choice.IDLE);
    }

    @Test
    void choose_givenLooseItemsThatDoNotFit_thenDepositsWhenNothingElse()
    {
        var choice = LabourPlan.choose(situation(true, false, true, false, taking(Chore.PICK_UP, 0, 1, false)));

        assertThat(choice).isEqualTo(Choice.DEPOSIT);
    }

    @Test
    void choose_givenLoadAndNothingLeft_thenDeposits()
    {
        assertThat(LabourPlan.choose(situation(true, false, true, true))).isEqualTo(Choice.DEPOSIT);
    }
}
