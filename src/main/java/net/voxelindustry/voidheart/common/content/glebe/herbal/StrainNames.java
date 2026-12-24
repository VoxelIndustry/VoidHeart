package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What strains are called. Each player keeps the names they gave, and a covenant reads its members' together: of two names for one strain the later
 * holds, a name taken back counting as one. Pure, and unit tested.
 */
public final class StrainNames
{
    /** The longest name, in characters, short enough for the Herbal's plates. */
    public static final int LONGEST = 24;

    /**
     * @param name what the strain was called, or blank where its name was taken back
     * @param at   when it was given: the game time, or just past the last name given if that was as late
     */
    public record Given(String name, long at)
    {
    }

    private StrainNames()
    {
    }

    /** When a name given now counts as given: past every other given, so that of two given on one tick the later still holds. */
    static long next(long now, Collection<Map<Genome, Given>> givens)
    {
        long next = now;
        for (var given : givens)
        {
            for (var name : given.values())
                next = Math.max(next, name.at() + 1);
        }
        return next;
    }

    /** Every strain's latest name among several players', names taken back included, so they stay so for whoever keeps them. */
    public static Map<Genome, Given> together(Collection<Map<Genome, Given>> givens)
    {
        var latest = new LinkedHashMap<Genome, Given>();
        for (var given : givens)
            given.forEach((strain, name) -> latest.merge(strain, name, (held, other) -> other.at() > held.at() ? other : held));
        return latest;
    }

    /** What one strain is called among several players' names, or null for one without a name. */
    static @Nullable String latest(Genome strain, Collection<Map<Genome, Given>> givens)
    {
        Given latest = null;
        for (var given : givens)
        {
            var name = given.get(strain);
            if (name != null && (latest == null || name.at() > latest.at()))
                latest = name;
        }
        return latest == null || latest.name().isBlank() ? null : latest.name();
    }

    /** What strains are called by these names, those taken back left out. */
    public static Map<Genome, String> standing(Map<Genome, Given> given)
    {
        var names = new HashMap<Genome, String>();
        given.forEach((strain, name) ->
        {
            if (!name.name().isBlank())
                names.put(strain, name.name());
        });
        return names;
    }

    /** A name as it is kept: no control or formatting characters, no space round it, and no longer than {@link #LONGEST}. */
    public static String clean(String name)
    {
        var kept = new StringBuilder();
        name.codePoints().filter(point -> !Character.isISOControl(point) && point != '§').forEach(kept::appendCodePoint);
        var trimmed = kept.toString().strip();
        if (trimmed.codePointCount(0, trimmed.length()) <= LONGEST)
            return trimmed;
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, LONGEST)).strip();
    }
}
