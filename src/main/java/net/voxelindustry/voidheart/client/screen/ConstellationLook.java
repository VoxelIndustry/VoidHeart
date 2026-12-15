package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Constellations;
import org.jspecify.annotations.Nullable;

/**
 * How a constellation is told apart without touching the colors of a research's state: the light behind its island and its sigil. Where its name sits is
 * worked out with the rest of the map, see {@link ResearchMapPlan}.
 *
 * @param rgb      the sigil and the name
 * @param lightRgb the void lit around its researches, dark enough for the state colors to keep reading over it
 * @param sigilU   where its sigil is in the atlas, when it has no texture of its own
 * @param sigil    a texture drawn whole as its sigil, or null for one in the atlas
 */
record ConstellationLook(int rgb, int lightRgb, int sigilU, @Nullable Identifier sigil)
{
    /** For a constellation no data gives a look to. */
    private static final ConstellationLook PLAIN = new ConstellationLook(0xB4B0A8, 0x34322E, 0, null);

    static ConstellationLook of(Constellation constellation)
    {
        return Constellations.style(constellation).map(style -> new ConstellationLook(style.colour(), style.light(), style.sigilU(), style.sigil().orElse(null)))
                .orElse(PLAIN);
    }
}
