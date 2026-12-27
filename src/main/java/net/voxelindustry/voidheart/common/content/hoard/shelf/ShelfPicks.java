package net.voxelindustry.voidheart.common.content.hoard.shelf;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a Hoard Shelf shows of its hoard: each place kept for a kind shows that kind alone, while any is held, and the others are filled from the kinds
 * its category follows. A kind shown stays where it stands until it runs out, however the counts move. None is shown twice on it, nor filled in while a
 * shelf of the same hoard near it has it, though two shelves may each keep a place for one kind. Pure, so it is unit tested.
 */
public final class ShelfPicks
{
    private ShelfPicks()
    {
    }

    /**
     * Another shelf of the same hoard nearby.
     *
     * @param kept  the kinds it has places kept for and can show
     * @param shown what each of its places shows
     * @param leads whether it keeps a kind the category filled both with, as those set up apart may be
     */
    public record Near<T>(List<@Nullable T> kept, List<@Nullable T> shown, boolean leads)
    {
    }

    /**
     * @param shown what the shelf shows until now
     * @return the kinds the shelves near it have, which its category leaves to them
     */
    public static <T> Set<T> elsewhere(List<@Nullable T> shown, Collection<Near<T>> near)
    {
        var elsewhere = new HashSet<T>();
        for (var shelf : near)
        {
            elsewhere.addAll(shelf.kept());
            for (var kind : shelf.shown())
                if (shelf.leads() || !shown.contains(kind))
                    elsewhere.add(kind);
        }
        elsewhere.remove(null);
        return elsewhere;
    }

    /**
     * @param kept    the kind each place is kept for, null where it follows the category
     * @param before  what each place showed until now
     * @param held    every kind the hoard holds
     * @param follows the held kinds the category takes in, those to show first leading
     * @return what each place shows, null where nothing stands
     */
    public static <T> List<@Nullable T> pick(List<@Nullable T> kept, List<@Nullable T> before, Collection<T> held, Collection<T> follows)
    {
        int places = kept.size();
        var shown = new ArrayList<@Nullable T>(Collections.nCopies(places, null));
        var taken = new HashSet<T>();
        for (int place = 0; place < places; place++)
        {
            var kind = kept.get(place);
            if (kind == null)
                continue;
            taken.add(kind);
            if (held.contains(kind))
                shown.set(place, kind);
        }
        for (int place = 0; place < places; place++)
        {
            var kind = before.get(place);
            if (kept.get(place) == null && kind != null && follows.contains(kind) && taken.add(kind))
                shown.set(place, kind);
        }
        var next = follows.iterator();
        for (int place = 0; place < places; place++)
        {
            while (kept.get(place) == null && shown.get(place) == null && next.hasNext())
            {
                var kind = next.next();
                if (taken.add(kind))
                    shown.set(place, kind);
            }
        }
        return shown;
    }
}
