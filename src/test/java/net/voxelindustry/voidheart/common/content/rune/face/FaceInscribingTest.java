package net.voxelindustry.voidheart.common.content.rune.face;

import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class FaceInscribingTest
{
    @Test
    void aFacePaysEveryGlyphAgainAndInkOfItsOwn()
    {
        var rune = new Rune(SlateSize.GREATER, List.of(new Placement(OFFERING, 0, 0, 0), new Placement(BURST, 2, 2, 0), new Placement(APPROACH, 0, 2, 0),
                new Placement(STILL, 0, 4, 0)));
        var price = FaceInscribing.Price.of(rune);

        assertThat(price.ink()).isEqualTo(RuneBalance.FACE_INK + BURST.shape().size() + APPROACH.shape().size());
        assertThat(price.levels()).isEqualTo(RuneBalance.ELEMENT_EXPERIENCE);
        assertThat(price.shards()).isEqualTo(Map.of(CrystalHabit.STILL, 1));
        assertThat(price.essence()).isNull();
        assertThat(price.essenceAmount()).isZero();
    }
}
