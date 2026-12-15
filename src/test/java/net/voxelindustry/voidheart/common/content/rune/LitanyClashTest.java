package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Litanies settle in a fixed order, the mod's own first, and two of one arrangement are found so the second can be warned of.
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
}
