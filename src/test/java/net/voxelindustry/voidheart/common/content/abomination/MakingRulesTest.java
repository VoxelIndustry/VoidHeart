package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.CALLING_NOT_OFFERED;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.MAKER_BLOOD_SMALL_ONLY;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.OVER_BUDGET;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.PLACE_TAKEN;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.TOO_FEW_RANKS;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.TOO_MANY_PARTS;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.UNKNOWN_PART;
import static org.assertj.core.api.Assertions.assertThat;

class MakingRulesTest
{
    private static final Set<AbominationPart> ALL_KNOWN = EnumSet.allOf(AbominationPart.class);

    private static AbominationDesign design(FrameSize size, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops, Calling calling)
    {
        return new AbominationDesign(size, FrameForm.FLESH, blood, parts, stops, calling, 0);
    }

    @Test
    void check_givenPlainSmallCompanion_thenNothingRefuses()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.CLAWS, AbominationPart.MAW), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 1, ALL_KNOWN, false)).isEmpty();
    }

    @Test
    void check_givenPartsOverTheMakersBudget_thenRefusesOverBudget()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.MAW), Set.of(),
                Calling.COMPANION);

        assertThat(design.weight()).isGreaterThan(AbominationBalance.budget(BloodTier.MAKER));
        assertThat(MakingRules.check(design, 1, ALL_KNOWN, false)).containsExactly(OVER_BUDGET);
    }

    @Test
    void check_givenMakersBloodInMediumFrame_thenRefusesIt()
    {
        var design = design(FrameSize.MEDIUM, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false)).containsExactly(MAKER_BLOOD_SMALL_ONLY);
    }

    @Test
    void check_givenRicherBloodInMediumFrame_thenNothingRefuses()
    {
        var design = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.LEGS, AbominationPart.MAW), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false)).isEmpty();
    }

    @Test
    void check_givenFewerRanksThanTheFrameNeeds_thenRefusesTooFewRanks()
    {
        var design = design(FrameSize.LARGE, BloodTier.ICHOR, List.of(), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false)).containsExactly(TOO_FEW_RANKS);
        assertThat(MakingRules.check(design, 3, ALL_KNOWN, false)).isEmpty();
    }

    @Test
    void check_givenNoRanks_thenEvenSmallRefuses()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 0, ALL_KNOWN, false)).containsExactly(TOO_FEW_RANKS);
    }

    @Test
    void check_givenPartNotLearned_thenRefusesUnknownPart()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.CLAWS), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 1, Set.of(AbominationPart.LEGS), false)).containsExactly(UNKNOWN_PART);
    }

    @Test
    void check_givenCallingNotBuiltYet_thenRefusesIt()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(), Set.of(), Calling.MOUNT);

        assertThat(MakingRules.check(design, 1, ALL_KNOWN, false)).containsExactly(CALLING_NOT_OFFERED);
    }

    @Test
    void check_givenPlaceAlreadyKept_thenRefusesPlaceTaken()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 1, ALL_KNOWN, true)).containsExactly(PLACE_TAKEN);
    }

    @Test
    void check_givenMorePartsThanSlots_thenRefusesTooManyParts()
    {
        var four = List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.POUCH, AbominationPart.ARMS);
        var three = four.subList(0, FrameSize.SMALL.slots());

        assertThat(MakingRules.check(design(FrameSize.SMALL, BloodTier.ICHOR, four, Set.of(), Calling.LABOURER), 1, ALL_KNOWN, false))
                .contains(TOO_MANY_PARTS);
        assertThat(MakingRules.check(design(FrameSize.SMALL, BloodTier.ICHOR, three, Set.of(), Calling.LABOURER), 1, ALL_KNOWN, false))
                .doesNotContain(TOO_MANY_PARTS);
    }

    @Test
    void check_givenEverythingWrong_thenListsEveryRefusal()
    {
        var design = design(FrameSize.LARGE, BloodTier.MAKER, List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.MAW), Set.of(),
                Calling.MOUNT);

        assertThat(MakingRules.check(design, 0, Set.of(), true))
                .containsExactly(OVER_BUDGET, MAKER_BLOOD_SMALL_ONLY, TOO_FEW_RANKS, UNKNOWN_PART, CALLING_NOT_OFFERED, PLACE_TAKEN);
    }

    @Test
    void blood_givenPartsAndBulk_thenAddsTheirWeightAndBulksShare()
    {
        var plain = design(FrameSize.SMALL, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION);
        var maw = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.MAW), Set.of(), Calling.COMPANION);
        var bulk = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.MAW), Set.of(OrganStop.BULK), Calling.COMPANION);

        assertThat(MakingRules.blood(plain)).isEqualTo(AbominationBalance.baseBlood(FrameSize.SMALL));
        assertThat(MakingRules.blood(maw)).isEqualTo(AbominationBalance.baseBlood(FrameSize.SMALL) + AbominationPart.MAW.weight());
        assertThat(MakingRules.blood(bulk)).isEqualTo(MakingRules.blood(maw) + AbominationBalance.BULK_BLOOD);
    }

    @Test
    void corruption_givenRicherBlood_thenNeverLess()
    {
        for (var size : FrameSize.values())
        {
            int maker = MakingRules.corruption(design(size, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION));
            int quickened = MakingRules.corruption(design(size, BloodTier.QUICKENED, List.of(), Set.of(), Calling.COMPANION));
            int ichor = MakingRules.corruption(design(size, BloodTier.ICHOR, List.of(), Set.of(), Calling.COMPANION));
            assertThat(maker).isPositive().isLessThanOrEqualTo(quickened);
            assertThat(quickened).isLessThanOrEqualTo(ichor);
        }
    }

    @Test
    void drawsOn_givenAnyCount_thenDrawsExactlyThatManyInsideTheHymn()
    {
        for (var size : FrameSize.values())
        {
            int ticks = AbominationBalance.hymnTicks(size);
            for (int draughts = 1; draughts <= 30; draughts++)
            {
                int count = draughts;
                var drawn = IntStream.range(0, ticks).filter(tick -> MakingRules.drawsOn(tick, count, ticks)).toArray();
                assertThat(drawn).as("%s with %d draughts", size, draughts).hasSize(draughts);
                // Never on the first tick, and the last one before the hymn closes
                assertThat(drawn[0]).isPositive();
                assertThat(drawn[drawn.length - 1]).isLessThan(ticks - 1);
            }
        }
    }

    @Test
    void drawsOn_givenOutsideTheHymnOrNoDraughts_thenNever()
    {
        assertThat(MakingRules.drawsOn(-1, 4, 600)).isFalse();
        assertThat(MakingRules.drawsOn(600, 4, 600)).isFalse();
        assertThat(IntStream.range(0, 600).anyMatch(tick -> MakingRules.drawsOn(tick, 0, 600))).isFalse();
    }
}
