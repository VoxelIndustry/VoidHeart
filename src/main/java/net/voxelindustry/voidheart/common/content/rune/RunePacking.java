package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lays a list of glyphs on a slate the first way that reads as a rune on a carrier, filling the slate cell by cell with every glyph and turn that covers
 * it. For review commands, which name a rune by its glyphs rather than graving it cell by cell.
 */
public final class RunePacking
{
    /** Placements tried before giving up, so a list that can never read doesn't search forever. */
    private static final int TRIES = 200_000;
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    private RunePacking()
    {
    }

    /**
     * What a packing found: the rune, or none with whether the search gave up before it had tried every way, rather than finding the glyphs never read.
     */
    public record Packed(@Nullable Rune rune, boolean exhausted)
    {
    }

    /** The first packing on the smallest slate up to {@code largest} that reads on the carrier, or null when none does. */
    public static @Nullable Rune pack(List<Glyph> glyphs, RuneCarrier carrier, SlateSize smallest, SlateSize largest)
    {
        return packing(glyphs, carrier, smallest, largest).rune();
    }

    /** As {@link #pack}, telling a search that ran out of tries apart from glyphs that never read. */
    public static Packed packing(List<Glyph> glyphs, RuneCarrier carrier, SlateSize smallest, SlateSize largest)
    {
        // The largest glyphs first, in one order whatever order they were named in, so the bounded search finds the same packing for any order
        glyphs = glyphs.stream().sorted(Comparator.comparingInt((Glyph glyph) -> -glyph.shape().size()).thenComparing(Comparator.naturalOrder())).toList();
        int area = glyphs.stream().mapToInt(glyph -> glyph.shape().size()).sum();
        boolean exhausted = false;
        for (var slate : SlateSize.values())
        {
            int spare = slate.grid() * slate.grid() - area;
            if (slate.ordinal() < smallest.ordinal() || !slate.fitsWithin(largest) || spare < 0)
                continue;
            int[] tries = { TRIES };
            var rune = pack(Rune.blank(slate), glyphs, carrier, tries, 0, spare);
            if (rune != null)
                return new Packed(rune, false);
            exhausted |= tries[0] < 0;
        }
        return new Packed(null, exhausted);
    }

    /**
     * Covers the first empty cell from {@code from} on with one of the glyphs left, or leaves it empty while the slate has cells to spare, so a slate the
     * glyphs all but fill is searched as quickly as a roomy one.
     */
    private static @Nullable Rune pack(Rune rune, List<Glyph> glyphs, RuneCarrier carrier, int[] tries, int from, int spare)
    {
        if (glyphs.isEmpty())
            return reads(rune, carrier) ? rune : null;
        int grid = rune.slate().grid();
        int cell = from;
        while (cell < grid * grid && rune.at(cell % grid, cell / grid) != null)
            cell++;
        if (cell >= grid * grid)
            return null;
        int cellX = cell % grid;
        int cellY = cell / grid;
        for (int i = 0; i < glyphs.size(); i++)
        {
            var glyph = glyphs.get(i);
            // The same glyph twice in a row would only try the same packings again
            if (i > 0 && glyphs.get(i - 1) == glyph)
                continue;
            var rest = new ArrayList<>(glyphs);
            rest.remove(i);
            var turns = new HashSet<Set<ComponentShape.Cell>>();
            for (int rotation = 0; rotation < 4; rotation++)
            {
                var cells = glyph.shape().rotated(rotation).cells();
                // A turn that looks the same as one tried already lays the same cells
                if (!turns.add(Set.copyOf(cells)))
                    continue;
                // Every cell before this one is settled, so the glyph's first cell is the one that covers it
                var first = cells.stream().min(Comparator.comparingInt(ComponentShape.Cell::y).thenComparingInt(ComponentShape.Cell::x)).orElseThrow();
                int x = cellX - first.x();
                int y = cellY - first.y();
                if (x < 0 || y < 0)
                    continue;
                if (--tries[0] < 0)
                    return null;
                if (rune.refusal(glyph, x, y, rotation) != null)
                    continue;
                var laid = rune.with(new Rune.Placement(glyph, x, y, rotation));
                if (loose(laid, cell + 1))
                    continue;
                var packed = pack(laid, rest, carrier, tries, cell + 1, spare);
                if (packed != null)
                    return packed;
            }
        }
        return spare > 0 && !loose(rune, cell + 1) ? pack(rune, glyphs, carrier, tries, cell + 1, spare - 1) : null;
    }

    /**
     * Whether a temper laid so far can never touch an element or a form, as every rune needs: none touches it, and every cell beside it is taken or was passed
     * over empty, those before {@code next}.
     */
    private static boolean loose(Rune rune, int next)
    {
        int grid = rune.slate().grid();
        var anchors = rune.placements().stream().filter(placement -> placement.glyph().role() == GlyphRole.ELEMENT || placement.glyph().role() == GlyphRole.FORM)
                .toList();
        for (var temper : rune.of(GlyphRole.TEMPER))
        {
            if (anchors.stream().anyMatch(temper::touches))
                continue;
            boolean open = false;
            for (var cell : temper.cells())
                for (var side : SIDES)
                {
                    int x = cell.x() + side[0];
                    int y = cell.y() + side[1];
                    if (x >= 0 && y >= 0 && x < grid && y < grid && y * grid + x >= next && rune.at(x, y) == null)
                        open = true;
                }
            if (!open)
                return true;
        }
        return false;
    }

    private static boolean reads(Rune rune, RuneCarrier carrier)
    {
        return (carrier == RuneCarrier.FACE || carrier == RuneCarrier.COMPLEX_NODE ? RuneEffects.resolveLaid(rune, carrier) : RuneEffects.resolve(rune, carrier)) != null;
    }
}
