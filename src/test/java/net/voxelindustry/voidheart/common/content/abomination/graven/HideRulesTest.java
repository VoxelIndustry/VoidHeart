package net.voxelindustry.voidheart.common.content.abomination.graven;

import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.graven.HideRules.Refusal;
import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class HideRulesTest
{
    private static final UUID MAKER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BODY  = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BODY2 = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static Rune rune(SlateSize slate, Placement... placements)
    {
        return new Rune(slate, List.of(placements));
    }

    // A Fiery Touch answering Wound, weight 5
    private static final Rune WOUND_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(WOUND, 3, 0, 0));

    // A Fiery Touch answering Heartbreak, which no creature sets off
    private static final Rune HEARTBREAK_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(HEARTBREAK, 0, 2, 0));

    private static final Rune STRIKE_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(STRIKE, 3, 0, 0));

    @Test
    void room_growsWithTheBody()
    {
        assertThat(HideRules.room(FrameSize.SMALL)).isEqualTo(1);
        assertThat(HideRules.room(FrameSize.MEDIUM)).isEqualTo(2);
        assertThat(HideRules.room(FrameSize.LARGE)).isEqualTo(3);
    }

    @Test
    void refusal_givenARuneTheBodyCannotRead_thenUnread()
    {
        assertThat(HideRules.refusal(STRIKE_TOUCH, List.of(), FrameSize.LARGE, 0, 5)).isEqualTo(Refusal.UNREAD);
    }

    @Test
    void refusal_givenHeartbreak_thenHeartless()
    {
        assertThat(MarkRules.reads(HEARTBREAK_TOUCH)).isTrue();
        assertThat(HideRules.refusal(HEARTBREAK_TOUCH, List.of(), FrameSize.LARGE, 0, 5)).isEqualTo(Refusal.HEARTLESS);
    }

    @Test
    void refusal_givenAFullHide_thenNoRoom()
    {
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(), FrameSize.SMALL, 0, 5)).isNull();
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH), FrameSize.SMALL, 5, 5)).isEqualTo(Refusal.NO_ROOM);
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH), FrameSize.MEDIUM, 5, 5)).isNull();
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH, WOUND_TOUCH, WOUND_TOUCH), FrameSize.LARGE, 15, 5)).isEqualTo(Refusal.NO_ROOM);
    }

    @Test
    void refusal_weighsEverythingTheMakerCarries()
    {
        // The Vein bears 10: 5 held already leaves room for one more of 5, not for 6
        assertThat(Strain.tolerance(1)).isEqualTo(10);
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(), FrameSize.LARGE, 5, 1)).isNull();
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(), FrameSize.LARGE, 6, 1)).isEqualTo(Refusal.TOO_HEAVY);
    }

    @Test
    void anAnswerCostsFleshByItsWeight_neverPastTheFloor()
    {
        assertThat(HideRules.price(WOUND_TOUCH)).isEqualTo(RuneBalance.castCost(WOUND_TOUCH) * HideRules.HEALTH_PER_CHARGE);
        assertThat(HideRules.price(HEARTBREAK_TOUCH)).isGreaterThan(HideRules.price(WOUND_TOUCH));

        float max = 45;
        float floor = max * HideRules.FLOOR_SHARE;
        assertThat(HideRules.affords(WOUND_TOUCH, max, max)).isTrue();
        assertThat(HideRules.affords(WOUND_TOUCH, floor + HideRules.price(WOUND_TOUCH) + 0.01F, max)).isTrue();
        assertThat(HideRules.affords(WOUND_TOUCH, floor + HideRules.price(WOUND_TOUCH) - 0.01F, max)).isFalse();
    }

    @Test
    void aBodyCanStillPayABrinkMarkJustBelowTheBrink()
    {
        float max = 18;
        float underBrink = max * RuneBalance.BRINK_SHARE - 0.5F;
        assertThat(HideRules.affords(WOUND_TOUCH, underBrink, max)).isTrue();
    }

    @Test
    void theMakersBodyMarksAndHidesShareOneTolerance()
    {
        // Marks already in hides leave less for the maker's own body
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(), 0, 2)).isNull();
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(), 21, 2)).isEqualTo(MarkRules.Refusal.TOO_HEAVY);
        assertThat(MarkRules.borne(List.of(WOUND_TOUCH), 20, 2)).isTrue();
        assertThat(MarkRules.borne(List.of(WOUND_TOUCH), 21, 2)).isFalse();
    }

    @Test
    void roster_keepsEachHideAndWeighsThemForTheMaker()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.keep(MAKER, FrameSize.MEDIUM, BODY2);

        assertThat(roster.engrave(MAKER, FrameSize.SMALL, BODY, WOUND_TOUCH)).isTrue();
        assertThat(roster.engrave(MAKER, FrameSize.MEDIUM, BODY2, WOUND_TOUCH)).isTrue();
        assertThat(roster.engrave(MAKER, FrameSize.LARGE, BODY, WOUND_TOUCH)).isFalse();

        assertThat(roster.marksOf(BODY)).containsExactly(WOUND_TOUCH);
        assertThat(roster.hideWeightOf(MAKER)).isEqualTo(10);

        assertThat(roster.scourNewest(BODY)).contains(WOUND_TOUCH);
        assertThat(roster.scourNewest(BODY)).isEmpty();
        assertThat(roster.hideWeightOf(MAKER)).isEqualTo(5);
    }

    @Test
    void roster_freesAHideWithItsPlace()
    {
        var roster = new AbominationRoster();
        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.engrave(MAKER, FrameSize.SMALL, BODY, WOUND_TOUCH);

        roster.release(MAKER, FrameSize.SMALL, BODY);

        assertThat(roster.marksOf(BODY)).isEmpty();
        assertThat(roster.hideWeightOf(MAKER)).isZero();

        roster.keep(MAKER, FrameSize.SMALL, BODY);
        roster.engrave(MAKER, FrameSize.SMALL, BODY, WOUND_TOUCH);
        roster.keep(MAKER, FrameSize.SMALL, BODY2);
        assertThat(roster.marksOf(BODY)).isEmpty();
    }
}
