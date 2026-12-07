package net.voxelindustry.voidheart.common.content.rune.complex;

import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Runes made up for complexes laid by the review command, which shows layouts and firing without composing a Graven Tablet: each node a different element, form and temper where they fit,
 * a Greater one adding a gate, packed from the slate's top left.
 */
public final class SampleRunes
{
    private static final Glyph[] ELEMENTS = { FIERY, STILLNESS, SUFFERING, VOID, OFFERING, CONTRAVOID };
    private static final Glyph[] FORMS    = { TOUCH, BURST, BOLT, WARD, CHAIN, BEAM };
    private static final int     TRIES    = 200_000;
    private static final Glyph[] TEMPERS  = { SEARING, STILL, WRUNG, DEEP, CLEAR, SCOURED };

    private SampleRunes()
    {
    }

    public static List<Rune> forNodes(List<SlateSize> sizes)
    {
        var runes = new ArrayList<Rune>();
        for (int node = 0; node < sizes.size(); node++)
        {
            var glyphs = new ArrayList<>(List.of(ELEMENTS[node % ELEMENTS.length], FORMS[node % FORMS.length], BLOCK, TEMPERS[node % TEMPERS.length]));
            if (sizes.get(node) != SlateSize.LESSER)
                glyphs.add(CONCORD);
            Rune rune = null;
            for (int count = glyphs.size(); rune == null && count > 0; count--)
                rune = pack(Rune.blank(sizes.get(node)), glyphs.subList(0, count), new int[] { TRIES });
            runes.add(rune);
        }
        return runes;
    }

    /**
     * Every glyph laid somewhere on the slate, searching each spot in turn, or null if they can't all fit within the tries left.
     */
    private static @Nullable Rune pack(Rune rune, List<Glyph> glyphs, int[] tries)
    {
        if (glyphs.isEmpty())
            return rune;
        int grid = rune.slate().grid();
        for (int y = 0; y < grid; y++)
            for (int x = 0; x < grid; x++)
                for (int rotation = 0; rotation < 4; rotation++)
                {
                    if (--tries[0] < 0)
                        return null;
                    if (rune.refusal(glyphs.getFirst(), x, y, rotation) != null)
                        continue;
                    var packed = pack(rune.with(new Rune.Placement(glyphs.getFirst(), x, y, rotation)), glyphs.subList(1, glyphs.size()), tries);
                    if (packed != null)
                        return packed;
                }
        return null;
    }
}
