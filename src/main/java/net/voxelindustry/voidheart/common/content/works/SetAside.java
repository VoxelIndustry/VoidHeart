package net.voxelindustry.voidheart.common.content.works;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * How a player sets aside the ways of making an item they don't want planned, such as a wasteful recipe among several. A way set aside stays aside
 * for every later plan, even when no way of the item is left and the item goes lacking, until the player brings it back: the works never fall back
 * on it by themselves.
 */
public final class SetAside
{
    private SetAside()
    {
    }

    /**
     * @param ways     the ids of every way of making the item
     * @param setAside the ids set aside now, for every item, oldest first
     * @param used     the way the plan uses for the item
     * @return the ids set aside once that way is, unchanged when it is none of the item's ways
     */
    public static Set<String> setAside(List<String> ways, Set<String> setAside, String used)
    {
        var next = new LinkedHashSet<>(setAside);
        if (ways.contains(used))
            next.add(used);
        return next;
    }

    /**
     * @return the ids set aside once the item's way set aside last is brought back, unchanged when none of its ways is set aside
     */
    public static Set<String> bringBack(List<String> ways, Set<String> setAside)
    {
        var next = new LinkedHashSet<>(setAside);
        var aside = new ArrayList<>(next);
        for (int index = aside.size() - 1; index >= 0; index--)
        {
            if (ways.contains(aside.get(index)))
            {
                next.remove(aside.get(index));
                break;
            }
        }
        return next;
    }
}
