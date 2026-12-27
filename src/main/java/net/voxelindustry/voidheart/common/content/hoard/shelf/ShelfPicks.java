package net.voxelindustry.voidheart.common.content.hoard.shelf;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * What a Hoard Shelf shows of its hoard: each place kept for a kind shows that kind alone, while any is held, and the others are filled from the kinds
 * its category follows. A kind shown stays where it stands until it runs out, however the counts move, and none is shown twice. Pure, so it is unit
 * tested.
 */
public final class ShelfPicks
{
    private ShelfPicks()
    {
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
