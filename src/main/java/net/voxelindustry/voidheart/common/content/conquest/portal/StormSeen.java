package net.voxelindustry.voidheart.common.content.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shows the many who fight over a landing by a few on each side, who fall in step with them: each side is seen whole when it is at its most, and with what
 * share of that it has left after. Pure and unit tested.
 */
final class StormSeen
{
    static final int PLACES = 12;

    private final Map<String, Integer> most = new HashMap<>(), seen = new HashMap<>();
    private int                        ourMost, stood;

    Storming show(Storm storm, boolean fought, List<WarSight.Bodies> comers)
    {
        boolean here = fought || storm == Storm.BREAKS;
        if (storm == Storm.NONE && !here || comers.isEmpty())
        {
            most.clear();
            seen.clear();
            return Storming.NONE;
        }
        comers.forEach(body -> most.merge(body.kind(), body.count(), Math::max));
        double room = comers.stream().mapToInt(body -> most.get(body.kind()) * takes(body.width())).sum() / (double) PLACES;
        return new Storming(storm != Storm.NONE, here, comers.stream().map(body ->
        {
            int whole = most.get(body.kind());
            int shown = seen.merge(body.kind(), Math.max(1, (int) (whole / Math.max(1, room))), Math::max);
            return new Storming.Foe(body.kind(), body.width(), (int) Math.ceil(shown * body.count() / (double) whole));
        }).toList());
    }

    private static int takes(int width)
    {
        return width >= 6 ? 3 : width >= 3 ? 2 : 1;
    }

    /** @param settled whether none has gone through just now, who isn't among those standing yet */
    int left(int garrison, int standing, boolean fought, boolean settled)
    {
        if (!fought || !settled)
        {
            ourMost = standing;
            stood = garrison;
            return garrison;
        }
        ourMost = Math.max(ourMost, standing);
        stood = Math.max(stood, garrison);
        return ourMost == 0 ? 0 : Math.min(garrison, (int) Math.ceil(stood * standing / (double) ourMost));
    }
}
