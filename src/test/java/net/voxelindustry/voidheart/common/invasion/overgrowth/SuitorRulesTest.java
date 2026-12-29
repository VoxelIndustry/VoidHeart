package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.SuitorRules.Quarry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SuitorRulesTest
{
    @Test
    void oneTripInThreeIsForAPlant()
    {
        int plants = 0;
        for (int roll = 0; roll < SuitorRules.PLANTS_ODDS; roll++)
            if (SuitorRules.looks(OvergrowthStage.BLOOM, roll, false, 0).getFirst() == Quarry.PLANT)
                plants++;
        assertThat(plants).isEqualTo(1);
    }

    @Test
    void itFetchesMoreOfAKindOnlyWhereItKeepsChangelings()
    {
        assertThat(SuitorRules.looks(OvergrowthStage.BLOOM, 1, false, 0)).containsExactly(Quarry.KIND, Quarry.PLANT);
        assertThat(SuitorRules.looks(OvergrowthStage.NURSERY, 1, false, 3)).containsExactly(Quarry.KIND, Quarry.MORE, Quarry.PLANT);
        assertThat(SuitorRules.looks(OvergrowthStage.NURSERY, 1, false, 4)).doesNotContain(Quarry.MORE);
    }

    @Test
    void satedItOnlyFetchesMoreOfWhatItHasAndLongestAtTheEnd()
    {
        assertThat(SuitorRules.looks(OvergrowthStage.BLOOM, 0, true, 0)).isEmpty();
        assertThat(SuitorRules.looks(OvergrowthStage.NURSERY, 0, true, 3)).containsExactly(Quarry.MORE);
        for (var stage : OvergrowthStage.values())
            assertThat(SuitorRules.sated(stage)).as("%s", stage).isPositive().isLessThanOrEqualTo(SuitorRules.sated(OvergrowthStage.EDEN));
    }

    @Test
    void itKeepsMoreAndSendsMoreAsItGrows()
    {
        for (int i = 1; i < OvergrowthStage.values().length; i++)
        {
            var last = OvergrowthStage.values()[i - 1];
            var stage = OvergrowthStage.values()[i];
            assertThat(SuitorRules.changelings(stage)).as("%s", stage).isGreaterThan(SuitorRules.changelings(last));
            assertThat(SuitorRules.out(stage)).as("%s", stage).isGreaterThanOrEqualTo(SuitorRules.out(last));
        }
    }

    @Test
    void aSleeperIsWalkedOffOnceItHasSleptWithRoomForIt()
    {
        assertThat(SuitorRules.hatches(OvergrowthStage.BLOOM, SuitorRules.HATCHES * 4, 0)).isFalse();
        assertThat(SuitorRules.hatches(OvergrowthStage.NURSERY, SuitorRules.HATCHES - 1, 0)).isFalse();
        assertThat(SuitorRules.hatches(OvergrowthStage.NURSERY, SuitorRules.HATCHES, 3)).isTrue();
        assertThat(SuitorRules.hatches(OvergrowthStage.NURSERY, SuitorRules.HATCHES, 4)).isFalse();
    }

    @Test
    void whatGoesUprightLiesOnItsBack()
    {
        assertThat(PodSize.of(0.6F, 1.95F).upright()).as("a villager").isTrue();
        assertThat(PodSize.of(0.9F, 1.4F).upright()).as("a cow").isFalse();
        var hen = PodSize.of(0.4F, 0.7F);
        var horse = PodSize.of(1.4F, 1.6F);
        assertThat(hen.half()).isLessThan(horse.half());
        assertThat(hen.high()).isLessThan(horse.high());
        for (var size : new PodSize[] { hen, horse, PodSize.of(0.6F, 1.95F) })
            assertThat(new int[] { size.half() % 2, size.deep() % 2, size.high() % 2 }).containsOnly(0);
    }

    @Test
    void itsWingsBeatUnevenlyAndHangNowAndThen()
    {
        var beat = new WingBeat(41);
        int hung = 0, turns = 0;
        float last = beat.angle(1), way = 0;
        for (int tick = 0; tick < 400; tick++)
        {
            beat.tick(1);
            float at = beat.angle(1);
            assertThat(at).isBetween(WingBeat.AHEAD - 1, WingBeat.BACK + 1);
            assertThat(beat.angle(0)).as("it goes on from where it was").isEqualTo(last);
            if (Math.abs(at - last) < 1.5F)
                hung++;
            if (Math.signum(at - last) != way)
            {
                way = Math.signum(at - last);
                turns++;
            }
            last = at;
        }
        assertThat(turns).as("beats").isGreaterThan(40);
        assertThat(hung).as("ticks it hung on them").isBetween(30, 200);
    }
}
