package net.voxelindustry.voidheart.common.content.rune.mark;

import net.voxelindustry.voidheart.common.content.abomination.graven.HideRules;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class PetMarkRosterTest
{
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID DOG   = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID HORSE = UUID.fromString("00000000-0000-0000-0000-000000000002");

    // A Fiery Touch answering Wound, weight 5
    private static final Rune WOUND_TOUCH = new Rune(SlateSize.LESSER,
            List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(WOUND, 3, 0, 0)));

    @Test
    void weightOf_countsEveryCreatureTheOwnerBearsAndNoOneElses()
    {
        var roster = new PetMarkRoster();
        roster.engrave(DOG, OWNER, WOUND_TOUCH);
        roster.engrave(HORSE, OTHER, WOUND_TOUCH);

        assertThat(roster.weightOf(OWNER)).isEqualTo(5);
        assertThat(roster.weightOf(OTHER)).isEqualTo(5);
    }

    @Test
    void engrave_givenACreatureCarryingAnothersMark_thenRefused()
    {
        var roster = new PetMarkRoster();
        roster.engrave(DOG, OTHER, WOUND_TOUCH);

        assertThat(roster.engrave(DOG, OWNER, WOUND_TOUCH)).isFalse();
        assertThat(roster.marksOf(DOG, OWNER)).isEmpty();
        assertThat(roster.marksOf(DOG, OTHER)).containsExactly(WOUND_TOUCH);
    }

    @Test
    void forget_freesTheOwnersTolerance()
    {
        var roster = new PetMarkRoster();
        roster.engrave(DOG, OWNER, WOUND_TOUCH);
        roster.forget(DOG);

        assertThat(roster.weightOf(OWNER)).isZero();
        assertThat(roster.of(DOG)).isEmpty();
    }

    @Test
    void scourNewest_takesTheMarkWhoeverBearsIt()
    {
        var roster = new PetMarkRoster();
        roster.engrave(DOG, OTHER, WOUND_TOUCH);

        assertThat(roster.scourNewest(DOG)).contains(WOUND_TOUCH);
        assertThat(roster.weightOf(OTHER)).isZero();
        assertThat(roster.scourNewest(DOG)).isEmpty();
    }

    @Test
    void refusal_givenACreatureAlreadyMarked_thenNoRoom()
    {
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(), PetMarks.ROOM, 0, 3)).isNull();
        assertThat(HideRules.refusal(WOUND_TOUCH, List.of(WOUND_TOUCH), PetMarks.ROOM, 5, 3)).isEqualTo(HideRules.Refusal.NO_ROOM);
    }
}
