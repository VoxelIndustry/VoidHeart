package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Litanies settle in a fixed order, the mod's own first, and two of the same glyphs are found so the second can be warned of.
 */
class LitanyClashTest
{
    private static Identifier id(String namespace, String path)
    {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }

    @Test
    void theModsOwnComeFirstThenById()
    {
        var sorted = List.of(id("zeta", "a"), id("voidheart", "z"), id("alpha", "b"), id("voidheart", "a")).stream().sorted(Litanies::byId).toList();
        assertThat(sorted).containsExactly(id("voidheart", "a"), id("voidheart", "z"), id("alpha", "b"), id("zeta", "a"));
    }

    @Test
    void litaniesOfOneArrangementClash()
    {
        var glaze = new Litany(Set.of(STILLNESS, BEAM), Set.of(Litany.Touch.of(STILLNESS, BEAM)));
        var other = new Litany(Set.of(FIERY, BURST), Set.of(Litany.Touch.of(BURST, FIERY)));
        var clashes = Litanies.clashes(Map.of(id("beta", "glaze"), glaze, id("voidheart", "rime"), glaze, id("alpha", "glaze"), glaze,
                id("alpha", "flare"), other));
        assertThat(clashes).containsExactly(List.of(id("voidheart", "rime"), id("alpha", "glaze"), id("beta", "glaze")));
    }

    @Test
    void litaniesOfTheSameGlyphsTouchingOtherwiseClash()
    {
        var chain = new Litany(Set.of(STILLNESS, BEAM, STILL), Set.of(Litany.Touch.of(STILLNESS, BEAM), Litany.Touch.of(BEAM, STILL)));
        var fork = new Litany(Set.of(STILLNESS, BEAM, STILL), Set.of(Litany.Touch.of(STILLNESS, BEAM), Litany.Touch.of(STILLNESS, STILL)));
        assertThat(Litanies.clashes(Map.of(id("voidheart", "chain"), chain, id("alpha", "fork"), fork)))
                .containsExactly(List.of(id("voidheart", "chain"), id("alpha", "fork")));
    }

    @Test
    void litaniesWhoseTouchesLeaveAGlyphApartAreFound()
    {
        var joined = new Litany(Set.of(STILLNESS, BEAM), Set.of(Litany.Touch.of(STILLNESS, BEAM)));
        var apart = new Litany(Set.of(FIERY, BURST), Set.of());
        assertThat(Litanies.unjoined(Map.of(id("alpha", "joined"), joined, id("alpha", "apart"), apart))).containsExactly(id("alpha", "apart"));
    }

    @Test
    void everyShippedLitanysTouchesJoinItsGlyphs() throws java.io.IOException
    {
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/data/voidheart/voidheart/litany")))
        {
            for (var file : files.toList())
            {
                var litany = Litany.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)))
                        .getOrThrow();
                assertThat(litany.touchesJoinAll()).as(file.getFileName().toString()).isTrue();
            }
        }
    }
}
