package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Lays a list of glyphs on a slate the first way that reads as a rune on a carrier, trying every place and turn of each glyph in order. For review
 * commands, which name a rune by its glyphs rather than graving it cell by cell.
 */
public final class RunePacking
{
    /** Placements tried before giving up, so a list that can never read doesn't search forever. */
    private static final int TRIES = 200_000;

    private RunePacking()
    {
    }

    /** The first packing on the smallest slate up to {@code largest} that reads on the carrier, or null when none does. */
    public static @Nullable Rune pack(List<Glyph> glyphs, RuneCarrier carrier, SlateSize smallest, SlateSize largest)
    {
        // The largest glyphs first, in one order whatever order they were named in, so the bounded search finds the same packing for any order
        glyphs = glyphs.stream().sorted(Comparator.comparingInt((Glyph glyph) -> -glyph.shape().size()).thenComparing(Comparator.naturalOrder())).toList();
        for (var slate : SlateSize.values())
        {
            if (slate.ordinal() < smallest.ordinal() || !slate.fitsWithin(largest))
                continue;
            var rune = pack(Rune.blank(slate), glyphs, carrier, new int[] { TRIES });
            if (rune != null)
                return rune;
        }
        return null;
    }

    private static @Nullable Rune pack(Rune rune, List<Glyph> glyphs, RuneCarrier carrier, int[] tries)
    {
        if (glyphs.isEmpty())
            return reads(rune, carrier) ? rune : null;
        int grid = rune.slate().grid();
        for (int y = 0; y < grid; y++)
            for (int x = 0; x < grid; x++)
                for (int rotation = 0; rotation < 4; rotation++)
                {
                    if (--tries[0] < 0)
                        return null;
                    if (rune.refusal(glyphs.getFirst(), x, y, rotation) != null)
                        continue;
                    var packed = pack(rune.with(new Rune.Placement(glyphs.getFirst(), x, y, rotation)), glyphs.subList(1, glyphs.size()), carrier, tries);
                    if (packed != null)
                        return packed;
                }
        return null;
    }

    private static boolean reads(Rune rune, RuneCarrier carrier)
    {
        return (carrier == RuneCarrier.FACE || carrier == RuneCarrier.COMPLEX_NODE ? RuneEffects.resolveLaid(rune, carrier) : RuneEffects.resolve(rune, carrier)) != null;
    }
}
