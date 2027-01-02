package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.MAKER_BLOOD_SMALL_ONLY;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.NO_SADDLE;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.OVER_BUDGET;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.PLACE_TAKEN;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.SADDLE_UNRIDDEN;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.SHORT_OF_BLOOD;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.TOO_FEW_RANKS;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.TOO_MANY_PARTS;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.TOO_SMALL_TO_RIDE;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.UNKNOWN_PART;
import static net.voxelindustry.voidheart.common.content.abomination.MakingRules.Refusal.UPRIGHT_UNRIDDEN;
import static org.assertj.core.api.Assertions.assertThat;

class MakingRulesTest
{
    private static final Set<AbominationPart> ALL_KNOWN = Set.of(AbominationPart.values());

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
    void check_givenAnUprightBody_thenRefusesOnlyASaddleOrARider()
    {
        for (var calling : Calling.values())
        {
            var bare = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.CLAWS), Set.of(), calling).withShape(BodyShape.BIPED);
            if (calling == Calling.MOUNT)
                assertThat(MakingRules.check(bare, 2, ALL_KNOWN, false)).contains(UPRIGHT_UNRIDDEN);
            else
                assertThat(MakingRules.check(bare, 2, ALL_KNOWN, false)).isEmpty();
        }
        var saddled = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.SADDLE_BACK), Set.of(), Calling.MOUNT);
        assertThat(MakingRules.check(saddled, 2, ALL_KNOWN, false)).isEmpty();
        assertThat(MakingRules.check(saddled.withShape(BodyShape.BIPED), 2, ALL_KNOWN, false)).containsExactly(UPRIGHT_UNRIDDEN);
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
    void check_givenMediumMountWithSaddleBack_thenNothingRefuses()
    {
        var design = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.SADDLE_BACK, AbominationPart.WINGS), Set.of(), Calling.MOUNT);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false)).isEmpty();
    }

    @Test
    void check_givenMountWithoutSaddleBack_thenRefusesNoSaddle()
    {
        var design = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.LEGS), Set.of(), Calling.MOUNT);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false)).containsExactly(NO_SADDLE);
    }

    @Test
    void check_givenSmallMount_thenRefusesTooSmallToRide()
    {
        var design = design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.SADDLE_BACK), Set.of(), Calling.MOUNT);

        assertThat(MakingRules.check(design, 1, ALL_KNOWN, false)).containsExactly(TOO_SMALL_TO_RIDE);
    }

    @Test
    void check_givenSaddleBackOnAnotherCalling_thenRefusesItUnridden()
    {
        var design = design(FrameSize.LARGE, BloodTier.ICHOR, List.of(AbominationPart.SADDLE_BACK), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(design, 3, ALL_KNOWN, false)).containsExactly(SADDLE_UNRIDDEN);
    }

    @Test
    void check_givenASaddledSoldier_thenOnlyASmallOrAnUprightOneIsRefused()
    {
        var design = design(FrameSize.LARGE, BloodTier.ICHOR, List.of(AbominationPart.SADDLE_BACK), Set.of(), Calling.SOLDIER);

        assertThat(MakingRules.check(design, 3, ALL_KNOWN, false)).isEmpty();
        assertThat(MakingRules.check(design.withShape(BodyShape.BIPED), 3, ALL_KNOWN, false)).containsExactly(UPRIGHT_UNRIDDEN);
        assertThat(MakingRules.check(design(FrameSize.SMALL, BloodTier.MAKER, List.of(AbominationPart.SADDLE_BACK), Set.of(), Calling.SOLDIER), 1, ALL_KNOWN, false))
                .containsExactly(TOO_SMALL_TO_RIDE);
    }

    @Test
    void check_givenEveryCalling_thenTheOrganOffersIt()
    {
        for (var calling : Calling.values())
            assertThat(calling.built()).as(calling.name()).isTrue();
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

        assertThat(MakingRules.check(design, 0, Set.of(), true, 0))
                .containsExactly(OVER_BUDGET, MAKER_BLOOD_SMALL_ONLY, TOO_FEW_RANKS, UNKNOWN_PART, SHORT_OF_BLOOD, PLACE_TAKEN, NO_SADDLE);
    }

    @Test
    void check_givenFontShortOfTheMakingsBlood_thenRefusesShortOfBlood()
    {
        var design = design(FrameSize.MEDIUM, BloodTier.QUICKENED, List.of(AbominationPart.LEGS), Set.of(), Calling.COMPANION);
        int needed = MakingRules.blood(design);

        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false, needed - 1)).containsExactly(SHORT_OF_BLOOD);
        assertThat(MakingRules.check(design, 2, ALL_KNOWN, false, needed)).isEmpty();
    }

    @Test
    void blood_givenTheHeaviestMakingOfEachBottledBlood_thenTheFontHoldsIt()
    {
        for (var size : FrameSize.values())
            for (var blood : List.of(BloodTier.QUICKENED, BloodTier.ICHOR))
            {
                int most = AbominationBalance.baseBlood(size) + AbominationBalance.budget(blood) + AbominationBalance.BULK_BLOOD;
                assertThat(most).as("%s of %s", size, blood).isLessThanOrEqualTo(AbominationBalance.FONT_DRAUGHTS);
            }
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

    @Test
    void check_givenAMawAndAFeedingMouth_thenRefusesOneMouth()
    {
        var both = design(FrameSize.LARGE, BloodTier.ICHOR, List.of(AbominationPart.MAW, AbominationPart.FEEDING_MOUTH), Set.of(), Calling.COMPANION);
        var mouth = design(FrameSize.LARGE, BloodTier.ICHOR, List.of(AbominationPart.FEEDING_MOUTH), Set.of(), Calling.COMPANION);

        assertThat(MakingRules.check(both, 3, ALL_KNOWN, false)).contains(MakingRules.Refusal.ONE_MOUTH);
        assertThat(MakingRules.check(mouth, 3, ALL_KNOWN, false)).doesNotContain(MakingRules.Refusal.ONE_MOUTH);
    }
}
