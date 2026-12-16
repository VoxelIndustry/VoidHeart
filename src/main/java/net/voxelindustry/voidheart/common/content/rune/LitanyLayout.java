package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where a litany's glyphs go on a slate that already holds some, for a pinned litany to lay itself out: the example its page shows when it fits, otherwise
 * the first arrangement found on that slate around what is already laid. Triggers are left where they lie, since a litany ignores them.
 */
public final class LitanyLayout
{
    public enum Status
    {
        /** The glyphs to add lay it out. */
        READY,
        /** The slate already holds it. */
        LAID,
        /** The slate holds a glyph the litany has no place for, or one twice. */
        FOREIGN,
        /** What is laid leaves no room for the rest, though an empty slate of this size would hold it. */
        CROWDED,
        /** No slate this size holds it. */
        TOO_SMALL
    }

    /**
     * @param status   what laying it out comes to
     * @param adding   what to lay, in order, when it is {@link Status#READY}
     * @param whole    the rune once laid, or the example to show where nothing can be laid
     * @param smallest the smallest slate that holds it, or null when none does
     */
    public record Plan(Status status, List<Placement> adding, @Nullable Rune whole, @Nullable SlateSize smallest)
    {
        public boolean ready()
        {
            return status == Status.READY;
        }
    }

    private LitanyLayout()
    {
    }

    /**
     * @param example the arrangement its page shows, tried first, or null
     * @param laid    the rune on the table now
     */
    public static Plan plan(Litany litany, @Nullable Rune example, Rune laid)
    {
        var smallest = smallest(litany, example);
        var fixed = new ArrayList<Placement>();
        var seen = new HashSet<Glyph>();
        for (var placement : laid.placements())
        {
            if (placement.glyph().role() == GlyphRole.TRIGGER)
                continue;
            if (!litany.glyphs().contains(placement.glyph()) || !seen.add(placement.glyph()))
                return new Plan(Status.FOREIGN, List.of(), shown(litany, example, laid.slate()), smallest);
            fixed.add(placement);
        }
        if (litany.matches(laid))
            return new Plan(Status.LAID, List.of(), laid, smallest);

        if (example != null && example.slate().fitsWithin(laid.slate()) && fitsAround(example, laid))
        {
            var adding = example.placements().stream().filter(placement -> !laid.placements().contains(placement)).toList();
            return new Plan(Status.READY, adding, withAll(laid, adding), smallest);
        }
        var found = solve(litany, laid);
        if (found != null)
            return new Plan(Status.READY, found, withAll(laid, found), smallest);
        if (smallest == null || !smallest.fitsWithin(laid.slate()))
            return new Plan(Status.TOO_SMALL, List.of(), shown(litany, example, smallest), smallest);
        return new Plan(Status.CROWDED, List.of(), shown(litany, example, laid.slate()), smallest);
    }

    /** The smallest slate an empty one of holds the litany, or null when even the largest can't. */
    public static @Nullable SlateSize smallest(Litany litany, @Nullable Rune example)
    {
        for (var size : SlateSize.values())
        {
            if (example != null && example.slate().fitsWithin(size) || solve(litany, Rune.blank(size)) != null)
                return size;
        }
        return null;
    }

    /** What the card shows where nothing can be laid: the example, or failing that an arrangement on a slate that holds it. */
    private static @Nullable Rune shown(Litany litany, @Nullable Rune example, @Nullable SlateSize size)
    {
        if (example != null)
            return example;
        if (size == null)
            return null;
        var blank = Rune.blank(size);
        var found = solve(litany, blank);
        return found == null ? null : withAll(blank, found);
    }

    /** Whether the example holds every glyph already laid where it lies, and none of its own lands on a trigger. */
    private static boolean fitsAround(Rune example, Rune laid)
    {
        for (var placement : laid.placements())
        {
            if (placement.glyph().role() == GlyphRole.TRIGGER)
            {
                if (example.placements().stream().anyMatch(other -> overlaps(other, placement)))
                    return false;
            }
            else if (!example.placements().contains(placement))
                return false;
        }
        return true;
    }

    private static Rune withAll(Rune rune, List<Placement> adding)
    {
        var whole = rune;
        for (var placement : adding)
            whole = whole.with(placement);
        return whole;
    }

    /**
     * The glyphs the slate lacks, placed so every pair of the litany's glyphs touches exactly as it asks, or null when there is no such place. Glyphs touching
     * the most others go first, and each next one beside those already placed, so the search stays small.
     */
    static @Nullable List<Placement> solve(Litany litany, Rune laid)
    {
        var placed = new ArrayList<Placement>();
        var present = new HashSet<Glyph>();
        for (var placement : laid.placements())
        {
            // Glyphs already laid touching as the litany doesn't ask can't be mended by adding more, so nothing laid around them would be it
            if (placement.glyph().role() != GlyphRole.TRIGGER && !agrees(litany, placement, placed))
                return null;
            placed.add(placement);
            present.add(placement.glyph());
        }
        var remaining = order(litany, present);
        int area = remaining.stream().mapToInt(glyph -> glyph.shape().size()).sum() + placed.stream().mapToInt(placement -> placement.glyph().shape().size()).sum();
        if (area > laid.slate().grid() * laid.slate().grid())
            return null;
        var adding = new ArrayList<Placement>();
        return search(litany, laid.slate().grid(), placed, remaining, 0, adding) ? adding : null;
    }

    private static List<Glyph> order(Litany litany, Set<Glyph> present)
    {
        var left = new ArrayList<>(litany.glyphs().stream().filter(glyph -> !present.contains(glyph)).toList());
        var ordered = new ArrayList<Glyph>();
        var reached = new HashSet<>(present);
        while (!left.isEmpty())
        {
            // The glyph tied to the most already reached, then to the most of all, then by its index so the order is fixed
            var next = left.stream().max(Comparator.<Glyph>comparingInt(glyph -> touchCount(litany, glyph, reached))
                    .thenComparingInt(glyph -> touchCount(litany, glyph, litany.glyphs()))
                    .thenComparing(Comparator.<Glyph>naturalOrder().reversed())).orElseThrow();
            left.remove(next);
            ordered.add(next);
            reached.add(next);
        }
        return ordered;
    }

    private static int touchCount(Litany litany, Glyph glyph, Set<Glyph> among)
    {
        int count = 0;
        for (var other : among)
            if (other != glyph && litany.touches().contains(Litany.Touch.of(glyph, other)))
                count++;
        return count;
    }

    private static boolean search(Litany litany, int grid, List<Placement> placed, List<Glyph> remaining, int index, List<Placement> adding)
    {
        if (index == remaining.size())
            return true;
        var glyph = remaining.get(index);
        var tried = new HashSet<Set<Cell>>();
        for (int rotation = 0; rotation < 4; rotation++)
        {
            var shape = glyph.shape().rotated(rotation);
            for (int y = 0; y + shape.height() <= grid; y++)
                for (int x = 0; x + shape.width() <= grid; x++)
                {
                    var candidate = new Placement(glyph, x, y, rotation);
                    // A turn that covers the same cells as one tried already, as a symmetric glyph's do, would only search the same again
                    if (!tried.add(candidate.cells()) || !agrees(litany, candidate, placed))
                        continue;
                    placed.add(candidate);
                    adding.add(candidate);
                    if (search(litany, grid, placed, remaining, index + 1, adding))
                        return true;
                    placed.removeLast();
                    adding.removeLast();
                }
        }
        return false;
    }

    /** Whether the candidate overlaps nothing and touches each of the litany's glyphs placed so far just as the litany asks. */
    private static boolean agrees(Litany litany, Placement candidate, List<Placement> placed)
    {
        for (var other : placed)
        {
            if (overlaps(candidate, other))
                return false;
            if (other.glyph().role() == GlyphRole.TRIGGER)
                continue;
            if (candidate.touches(other) != litany.touches().contains(Litany.Touch.of(candidate.glyph(), other.glyph())))
                return false;
        }
        return true;
    }

    private static boolean overlaps(Placement one, Placement other)
    {
        var theirs = other.cells();
        return one.cells().stream().anyMatch(theirs::contains);
    }
}
