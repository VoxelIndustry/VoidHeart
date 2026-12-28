package net.voxelindustry.voidheart.common.content.hoard.shelf;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a Hoard Shelf shows of its hoard, each place standing for one item of it: a kind held three times may stand at three places, on this shelf or on
 * those of the same hoard near it, but never at a fourth. Places kept for a kind come first, then the others are filled from the kinds the category
 * follows, those standing the least often leading, so that every kind stands once before any stands twice. What is shown stays where it stands while
 * there is enough of it, but for one of a kind standing several times, which gives way to a kind standing nowhere. Pure, so it is unit tested.
 */
public final class ShelfPicks
{
    private ShelfPicks()
    {
    }

    /**
     * Another shelf of the same hoard nearby.
     *
     * @param standing the kind of each place kept for one that stands there
     * @param waiting  the kind of each place kept for one it can show, but where none stands
     * @param filled   the kind of each other place showing one
     * @param leads    whether it comes first where the hoard holds too few for both
     */
    public record Near<T>(List<T> standing, List<T> waiting, List<T> filled, boolean leads)
    {
    }

    /**
     * @param kept    the kind each place is kept for, null where it follows the category
     * @param before  what each place showed until now
     * @param held    how many of each kind the hoard holds
     * @param follows the held kinds the category takes in, those to show first leading
     * @param near    the shelves of the same hoard near it
     * @return what each place shows, null where nothing stands
     */
    public static <T> List<@Nullable T> pick(List<@Nullable T> kept, List<@Nullable T> before, Map<T, Long> held, Collection<T> follows, Collection<Near<T>> near)
    {
        int places = kept.size();
        var shown = new ArrayList<@Nullable T>(Collections.nCopies(places, null));

        // Kept places, those already showing their kind first, on any of the shelves, and only then by which shelf leads
        var first = new HashMap<T, Long>();
        // Every place kept for a kind, here or nearby, which filled ones leave to it
        var claimed = new HashMap<T, Long>();
        for (var shelf : near)
        {
            shelf.standing().forEach(kind -> add(claimed, kind));
            shelf.waiting().forEach(kind -> add(claimed, kind));
            if (shelf.leads())
                shelf.standing().forEach(kind -> add(first, kind));
        }
        for (boolean standing : new boolean[] { true, false })
        {
            if (!standing)
                for (var shelf : near)
                    (shelf.leads() ? shelf.waiting() : shelf.standing()).forEach(kind -> add(first, kind));
            for (int place = 0; place < places; place++)
            {
                var kind = kept.get(place);
                if (kind == null || kind.equals(before.get(place)) != standing)
                    continue;
                add(claimed, kind);
                if (count(first, kind) < count(held, kind))
                {
                    add(first, kind);
                    shown.set(place, kind);
                }
            }
        }

        // Filled places stay as they are, but where there are too few for those of leading shelves too
        var ahead = new HashMap<>(claimed);
        for (var shelf : near)
            for (var kind : shelf.filled())
            {
                add(claimed, kind);
                if (shelf.leads())
                    add(ahead, kind);
            }
        for (int place = 0; place < places; place++)
        {
            var kind = before.get(place);
            if (kept.get(place) != null || kind == null || !follows.contains(kind) || count(ahead, kind) >= count(held, kind))
                continue;
            add(ahead, kind);
            add(claimed, kind);
            shown.set(place, kind);
        }

        for (int place = 0; place < places; place++)
        {
            if (kept.get(place) != null || shown.get(place) != null)
                continue;
            var next = rarest(follows, held, claimed);
            if (next == null)
                break;
            add(claimed, next);
            shown.set(place, next);
        }

        // With no place left, a kind standing nowhere takes that of one standing several times
        while (true)
        {
            var next = rarest(follows, held, claimed);
            if (next == null || count(claimed, next) > 0)
                return shown;
            int most = -1;
            for (int place = 0; place < places; place++)
                if (kept.get(place) == null && shown.get(place) != null && count(claimed, shown.get(place)) > 1
                        && (most < 0 || count(claimed, shown.get(place)) >= count(claimed, shown.get(most))))
                    most = place;
            if (most < 0)
                return shown;
            claimed.merge(shown.get(most), -1L, Long::sum);
            add(claimed, next);
            shown.set(most, next);
        }
    }

    /** @return the kind with some left to stand that stands the least often, the first of them where several do, or null with none left */
    private static <T> @Nullable T rarest(Collection<T> follows, Map<T, Long> held, Map<T, Long> claimed)
    {
        T rarest = null;
        for (var kind : follows)
            if (count(claimed, kind) < count(held, kind) && (rarest == null || count(claimed, kind) < count(claimed, rarest)))
                rarest = kind;
        return rarest;
    }

    private static <T> long count(Map<T, Long> counts, T kind)
    {
        return counts.getOrDefault(kind, 0L);
    }

    private static <T> void add(Map<T, Long> counts, T kind)
    {
        counts.merge(kind, 1L, Long::sum);
    }
}
