package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuneHeftTest
{
    @Test
    void againstItsHolderARuneIsBorneEasilyWeighsOnThemOrIsBeyondThem()
    {
        assertThat(RuneText.heft(5, 45)).isEqualTo("bear_easily");
        assertThat(RuneText.heft(35, 45)).isEqualTo("bear_on_you");
        assertThat(RuneText.heft(45, 45)).isEqualTo("bear_on_you");
        assertThat(RuneText.heft(46, 45)).isEqualTo("bear_beyond");
    }

    @Test
    void withNoHolderKnownItReadsByItsOwnWeight()
    {
        assertThat(RuneText.heft(0, 0)).isEqualTo("none");
        assertThat(RuneText.heft(RuneBalance.HEFT_LIGHT, 0)).isEqualTo("light");
        assertThat(RuneText.heft(RuneBalance.HEFT_HEAVY, 0)).isEqualTo("heavy");
        assertThat(RuneText.heft(RuneBalance.HEFT_HEAVY + 1, 0)).isEqualTo("grave");
    }

    @Test
    void aRuneNamedByItsGlyphsPacksTheSameInAnyOrder()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var named = List.of(Glyph.SCOURED, Glyph.STILL, Glyph.SEARING, Glyph.CAST, Glyph.TOUCH, Glyph.FIERY);
        var reversed = List.of(Glyph.FIERY, Glyph.TOUCH, Glyph.CAST, Glyph.SEARING, Glyph.STILL, Glyph.SCOURED);

        var packed = RunePacking.pack(named, RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(packed).isNotNull();
        assertThat(RunePacking.pack(reversed, RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.LESSER)).isEqualTo(packed);
    }

    @Test
    void glyphsThatFillAGreaterSlateStillPackInTime()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var glyphs = List.of(Glyph.FIERY, Glyph.BEAM, Glyph.CAST, Glyph.STILL, Glyph.DEEP, Glyph.CLEAR, Glyph.FOULED);

        var packed = RunePacking.packing(glyphs, RuneCarrier.STAFF, SlateSize.GREATER, SlateSize.GREATER);
        assertThat(packed.rune()).isNotNull();
        assertThat(packed.exhausted()).isFalse();
    }
}
