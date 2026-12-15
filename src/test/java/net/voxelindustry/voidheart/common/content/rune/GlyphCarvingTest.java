package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GlyphCarvingTest
{
    @Test
    void eachCarvingHoldsItsOwnGlyphs()
    {
        var seen = new java.util.TreeSet<Glyph>();
        for (var carving : GlyphCarving.values())
        {
            assertThat(carving.glyphs()).as(carving.name()).hasSize(2);
            for (var glyph : carving.glyphs())
                assertThat(seen.add(glyph)).as("%s held twice", glyph).isTrue();
        }
    }

    @Test
    void unknownTo_leavesOutWhatIsKnown()
    {
        assertThat(GlyphCarving.MONOLITH.unknownTo(Set.of()::contains)).containsExactly(Glyph.FALL, Glyph.APPROACH);
        assertThat(GlyphCarving.MONOLITH.unknownTo(Set.of(Glyph.FALL)::contains)).containsExactly(Glyph.APPROACH);
        assertThat(GlyphCarving.MONOLITH.unknownTo(Set.of(Glyph.FALL, Glyph.APPROACH)::contains)).isEmpty();
    }
}
