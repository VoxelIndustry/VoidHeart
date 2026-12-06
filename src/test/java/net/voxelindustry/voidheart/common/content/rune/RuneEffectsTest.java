package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects.Cast;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneEffectsTest
{
    private static Rune rune(Placement... placements)
    {
        return new Rune(SlateSize.LESSER, List.of(placements));
    }

    @Test
    void elementAndFormNameTheCast()
    {
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 0, 2, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.FIERY_TOUCH);
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(BOLT, 0, 2, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.FIERY_BOLT);
        assertThat(RuneEffects.resolve(rune(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)), RuneCarrier.STAFF)).isEqualTo(Cast.STILLNESS_TOUCH);
        assertThat(RuneEffects.resolve(rune(new Placement(STILLNESS, 0, 0, 0), new Placement(BOLT, 0, 2, 0)), RuneCarrier.STAFF))
                .isEqualTo(Cast.STILLNESS_BOLT);
    }

    @Test
    void aTemperDoesNotChangeTheCast()
    {
        var tempered = rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0));
        assertThat(RuneEffects.resolve(tempered, RuneCarrier.STAFF)).isEqualTo(Cast.FIERY_TOUCH);
    }

    @Test
    void aRuneThatDoesNotReadCastsNothing()
    {
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0)), RuneCarrier.STAFF)).isNull();
        // A weapon needs a trigger the staff does not
        assertThat(RuneEffects.resolve(rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)), RuneCarrier.WEAPON)).isNull();
    }

    @Test
    void castsNotYetBuiltAnswerNothing()
    {
        assertThat(RuneEffects.resolve(rune(new Placement(SUFFERING, 0, 0, 0), new Placement(TOUCH, 0, 2, 0)), RuneCarrier.STAFF)).isNull();
    }

    @Test
    void onlyBoltsFly()
    {
        for (var cast : Cast.values())
            assertThat(cast.flies()).isEqualTo(cast.form() == BOLT);
    }
}
