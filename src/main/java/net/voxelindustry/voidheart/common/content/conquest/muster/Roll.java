package net.voxelindustry.voidheart.common.content.conquest.muster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** How many of each score a squad takes. The first score's soldiers stand in front and march first. Pure and unit tested. */
public record Roll(List<Entry> entries)
{
    public static final int  SCORES = 3;
    public static final Roll NONE   = new Roll(List.of());

    public record Entry(AbominationDesign design, int count)
    {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AbominationDesign.CODEC.fieldOf("design").forGetter(Entry::design),
                Codec.INT.fieldOf("count").forGetter(Entry::count)
        ).apply(instance, Entry::new));
    }

    public static final Codec<Roll> CODEC = Entry.CODEC.listOf().xmap(Roll::new, Roll::entries);

    public Roll
    {
        entries = entries.stream().filter(entry -> entry.count() > 0).limit(SCORES).toList();
    }

    public int total()
    {
        return entries.stream().mapToInt(Entry::count).sum();
    }

    public int count(AbominationDesign design)
    {
        return entries.stream().filter(entry -> same(entry.design(), design)).mapToInt(Entry::count).sum();
    }

    /** The design of whoever stands in a place, or null past the last. */
    public @Nullable AbominationDesign at(int place)
    {
        int first = 0;
        for (var entry : entries)
        {
            first += entry.count();
            if (place < first)
                return entry.design();
        }
        return null;
    }

    /** The roll with more or fewer of a design, as far as a squad of so many at most has room for them. */
    public Roll with(AbominationDesign design, int more, int most)
    {
        int now = count(design), wanted = Math.clamp(now + more, 0, Math.max(now, now + most - total()));
        var changed = new ArrayList<Entry>();
        for (var entry : entries)
            changed.add(same(entry.design(), design) ? new Entry(entry.design(), wanted) : entry);
        if (now == 0)
        {
            if (entries.size() == SCORES)
                return this;
            changed.add(new Entry(design, wanted));
        }
        return new Roll(changed);
    }

    /** Whether two bodies are of one score. A line sews parts on in the order its racks allow, so their order tells nothing. */
    public static boolean same(AbominationDesign one, AbominationDesign other)
    {
        return one.size() == other.size() && one.form().equals(other.form()) && one.blood() == other.blood() && one.shape() == other.shape() && one.seed() == other.seed()
                && one.stops().equals(other.stops()) && Objects.equals(one.graft(), other.graft()) && new HashSet<>(one.parts()).equals(new HashSet<>(other.parts()));
    }
}
