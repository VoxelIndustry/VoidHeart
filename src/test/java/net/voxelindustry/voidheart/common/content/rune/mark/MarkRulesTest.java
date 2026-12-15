package net.voxelindustry.voidheart.common.content.rune.mark;

import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules.Refusal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class MarkRulesTest
{
    private static Rune rune(SlateSize slate, Placement... placements)
    {
        return new Rune(slate, List.of(placements));
    }

    // A Fiery Touch answering Wound, weight 5:
    //   F F T W
    //   . F F .
    private static final Rune WOUND_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(WOUND, 3, 0, 0));

    // A Fiery Touch answering Heartbreak, weight 10, the trigger only the body offers
    private static final Rune HEARTBREAK_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(HEARTBREAK, 0, 2, 0));

    // Weighs 40 whatever its layout, as marks already carried are only weighed
    private static final Rune HEAVY = rune(SlateSize.SUPREME,
            new Placement(BURST, 0, 0, 0), new Placement(WARD, 3, 0, 0), new Placement(WRUNG, 0, 4, 0));

    @Test
    void oneMarkForEachGraftPastTheHeart()
    {
        assertThat(MarkRules.room(0)).isZero();
        assertThat(MarkRules.room(1)).isZero();
        assertThat(MarkRules.room(2)).isEqualTo(1);
        assertThat(MarkRules.room(5)).isEqualTo(4).isEqualTo(MarkRules.MOST);
        assertThat(MarkRules.room(9)).isEqualTo(MarkRules.MOST);
    }

    @Test
    void theBodyReadsItsOwnTriggersOnALesserSlate()
    {
        assertThat(MarkRules.reads(WOUND_TOUCH)).isTrue();
        assertThat(MarkRules.reads(HEARTBREAK_TOUCH)).isTrue();
        assertThat(MarkRules.reads(Rune.blank(SlateSize.LESSER))).isFalse();

        var strike = rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(STRIKE, 3, 0, 0));
        assertThat(MarkRules.refusal(strike, List.of(), 5)).isEqualTo(Refusal.UNREAD);

        var greater = new Rune(SlateSize.GREATER, WOUND_TOUCH.placements());
        assertThat(MarkRules.refusal(greater, List.of(), 5)).isEqualTo(Refusal.UNREAD);
    }

    @Test
    void aBodyWithEveryGraftMarkedRefusesAnother()
    {
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(), 1)).isEqualTo(Refusal.NO_ROOM);
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(), 2)).isNull();
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH), 2)).isEqualTo(Refusal.NO_ROOM);
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH), 3)).isNull();
    }

    @Test
    void allMarksTogetherFitWhatTheBodyBearsOnItsOwn()
    {
        // The Marrow bears 45: 40 carried leaves room for a mark of 5, not of 10
        assertThat(HEAVY.weight()).isEqualTo(40);
        assertThat(MarkRules.refusal(WOUND_TOUCH, List.of(HEAVY), 3)).isNull();
        assertThat(MarkRules.refusal(HEARTBREAK_TOUCH, List.of(HEAVY), 3)).isEqualTo(Refusal.TOO_HEAVY);
        assertThat(MarkRules.weight(List.of(HEAVY, WOUND_TOUCH))).isEqualTo(45);
        assertThat(MarkRules.borne(List.of(HEAVY, WOUND_TOUCH), 3)).isTrue();
        assertThat(MarkRules.borne(List.of(HEAVY, HEARTBREAK_TOUCH), 3)).isFalse();
    }

    @Test
    void anAnswerCostsHungerByItsWeight()
    {
        assertThat(MarkRules.exhaustion(WOUND_TOUCH)).isEqualTo(RuneBalance.castCost(WOUND_TOUCH) * MarkRules.EXHAUSTION_PER_CHARGE);
        assertThat(MarkRules.exhaustion(HEARTBREAK_TOUCH)).isGreaterThan(MarkRules.exhaustion(WOUND_TOUCH));
    }

    @Test
    void saltTakesTheNewestMarkFirst()
    {
        var marks = BodyMarks.NONE.with(WOUND_TOUCH).with(HEARTBREAK_TOUCH);
        assertThat(marks.withoutNewest().marks()).containsExactly(WOUND_TOUCH);
        assertThat(marks.withoutNewest().withoutNewest().isEmpty()).isTrue();
        assertThat(BodyMarks.NONE.withoutNewest()).isEqualTo(BodyMarks.NONE);
    }
}
