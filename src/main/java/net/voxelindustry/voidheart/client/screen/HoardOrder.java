package net.voxelindustry.voidheart.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * How the hoard view orders its plates, and how it keeps them still while the player works the hoard, so a plate never slides away under the cursor.
 */
public final class HoardOrder
{
    /** Ticks the plates stay where they are after the last take or put, before they are sorted again. */
    public static final int HOLD_TICKS = 60;

    /**
     * The ways the plates can be sorted, cycled by the sort plate.
     */
    public enum Sort
    {
        COUNT, NAME, MOD;

        public Sort next()
        {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private HoardOrder()
    {
    }

    /** A kind the search does not find. */
    public static final int NO_MATCH      = -1;
    /** A kind found by its name, shown first. */
    public static final int NAME_MATCH    = 0;
    /** A kind found only by what its tooltip says, shown after those found by name. */
    public static final int TOOLTIP_MATCH = 1;

    /**
     * How a search finds a kind: by its name first, and only failing that by the rest of its tooltip, which is not read otherwise.
     *
     * @param query   what was typed, trimmed and in lower case; empty finds everything by name
     * @param name    the kind's name
     * @param tooltip the tooltip's lines under the name
     */
    public static int match(String query, String name, Supplier<String> tooltip)
    {
        if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query))
            return NAME_MATCH;
        return tooltip.get().toLowerCase(Locale.ROOT).contains(query) ? TOOLTIP_MATCH : NO_MATCH;
    }

    /**
     * Keeps the plates where they were: each one shown before stays in its place with its new count, or emptied if none is left, and kinds that were not
     * shown before go after them in order.
     *
     * @param previous the plates as shown
     * @param current  the listing just arrived, already filtered
     * @param key      what tells two plates of the same kind apart
     * @param emptied  a plate of the same kind with none left
     * @param order    how new kinds are sorted among themselves
     */
    public static <T> List<T> held(List<T> previous, List<T> current, Function<T, ?> key, UnaryOperator<T> emptied, Comparator<T> order)
    {
        var now = new HashMap<Object, T>();
        for (var entry : current)
            now.put(key.apply(entry), entry);

        var result = new ArrayList<T>(Math.max(previous.size(), current.size()));
        var placed = new HashSet<>();
        for (var entry : previous)
        {
            var kind = key.apply(entry);
            if (!placed.add(kind))
                continue;
            var fresh = now.get(kind);
            result.add(fresh != null ? fresh : emptied.apply(entry));
        }

        var added = new ArrayList<T>();
        for (var entry : current)
            if (!placed.contains(key.apply(entry)))
                added.add(entry);
        added.sort(order);
        result.addAll(added);
        return result;
    }
}
