package net.voxelindustry.voidheart.common.content.hoard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.UUID;

/**
 * What a covenant's members did with its hoard, merged per member per five minutes. Past thirty days the periods are merged again into whole days, so
 * the ledger never grows with every move but keeps who did what. It counts the things themselves, whatever they are: items and essence in game.
 *
 * @param <S> what was moved
 */
public final class HoardLedger<S>
{
    public static final long MINUTE = 60_000L;
    /** How long one period merges a member's moves. */
    public static final long PERIOD = 5 * MINUTE;
    public static final long DAY = 24 * 60 * MINUTE;
    /** How long periods are kept before being merged into whole days. */
    public static final long KEPT = 30 * DAY;

    public enum Kind
    {
        /** Put into the hoard. */
        PUT,
        /** Taken out of it. */
        TOOK,
        /** Crafted by works that drew on or crafted into it, counting what was made rather than what it took. */
        CRAFTED,
        /** An order for it cancelled, counting what it was to make. */
        CANCELLED
    }

    public record Line<S>(Kind kind, S subject, long count)
    {
    }

    /**
     * One member's moves in one period, or in one whole day once past {@link #KEPT}.
     *
     * @param start when the period began, in milliseconds since the epoch
     */
    public record Event<S>(long start, boolean day, UUID member, List<Line<S>> lines)
    {
        public Cursor cursor()
        {
            return new Cursor(start, member);
        }
    }

    /**
     * Where a page ended: the next page starts with the event after it, older or of a member after it in the same period.
     */
    public record Cursor(long start, UUID member)
    {
    }

    private record Key<S>(Kind kind, S subject)
    {
    }

    private static final class Bucket<S>
    {
        private boolean day;
        private final Map<UUID, Map<Key<S>, Long>> members = new TreeMap<>();
    }

    /** By start, newest first. */
    private final NavigableMap<Long, Bucket<S>> buckets = new TreeMap<>(Comparator.reverseOrder());

    public boolean isEmpty()
    {
        return buckets.isEmpty();
    }

    /**
     * Counts a move into the member's line for the period now falls in. A negative count takes back what was just counted, as when a move is undone,
     * never below none.
     */
    public void record(long now, UUID member, Kind kind, S subject, long count)
    {
        if (count == 0)
            return;
        compact(now);
        var start = Math.floorDiv(now, PERIOD) * PERIOD;
        var bucket = buckets.get(start);
        if (bucket == null)
        {
            if (count < 0)
                return;
            bucket = new Bucket<>();
            buckets.put(start, bucket);
        }
        var lines = bucket.members.computeIfAbsent(member, id -> new LinkedHashMap<>());
        var total = lines.getOrDefault(new Key<>(kind, subject), 0L) + count;
        if (total > 0)
            lines.put(new Key<>(kind, subject), total);
        else
            lines.remove(new Key<>(kind, subject));
        if (lines.isEmpty())
            bucket.members.remove(member);
        if (bucket.members.isEmpty())
            buckets.remove(start);
    }

    /**
     * @return where periods end and whole days begin: the start of the day thirty days back
     */
    static long cutoff(long now)
    {
        return Math.floorDiv(now - KEPT, DAY) * DAY;
    }

    /**
     * Merges every period older than thirty days into its whole day.
     *
     * @return whether any was merged
     */
    public boolean compact(long now)
    {
        if (buckets.isEmpty())
            return false;
        var cutoff = cutoff(now);
        // Newest first, so the oldest is the last
        if (buckets.lastKey() >= cutoff)
            return false;
        var merged = false;
        for (var start : new ArrayList<>(buckets.tailMap(cutoff, false).keySet()))
        {
            var bucket = buckets.get(start);
            if (bucket.day)
                continue;
            buckets.remove(start);
            var dayStart = Math.floorDiv(start, DAY) * DAY;
            var day = buckets.computeIfAbsent(dayStart, at -> new Bucket<>());
            day.day = true;
            bucket.members.forEach((member, lines) ->
            {
                var into = day.members.computeIfAbsent(member, id -> new LinkedHashMap<>());
                lines.forEach((key, count) -> into.merge(key, count, Long::sum));
            });
            merged = true;
        }
        return merged;
    }

    /**
     * @param after where the last page ended, or null for the newest
     * @return up to size events after it, newest first, a period's members in a steady order
     */
    public List<Event<S>> page(@Nullable Cursor after, int size)
    {
        var page = new ArrayList<Event<S>>();
        var from = after == null ? buckets : buckets.tailMap(after.start(), true);
        for (var entry : from.entrySet())
        {
            for (var member : entry.getValue().members.entrySet())
            {
                if (after != null && entry.getKey() == after.start() && member.getKey().compareTo(after.member()) <= 0)
                    continue;
                if (page.size() >= size)
                    return page;
                var lines = new ArrayList<Line<S>>();
                member.getValue().forEach((key, count) -> lines.add(new Line<>(key.kind(), key.subject(), count)));
                lines.sort(Comparator.comparing(Line::kind));
                page.add(new Event<>(entry.getKey(), entry.getValue().day, member.getKey(), List.copyOf(lines)));
            }
        }
        return page;
    }

    /**
     * @return how many events it holds, each a member's period or day
     */
    public int size()
    {
        return buckets.values().stream().mapToInt(bucket -> bucket.members.size()).sum();
    }

    private record SavedLine<S>(UUID member, Kind kind, S subject, long count)
    {
    }

    private record SavedBucket<S>(long start, boolean day, List<SavedLine<S>> lines)
    {
    }

    /**
     * @return a codec saving the ledger as its periods, each a flat list of lines, with what was moved saved by the given codec
     */
    public static <S> Codec<HoardLedger<S>> codec(Codec<S> subject)
    {
        Codec<Kind> kind = Codec.STRING.xmap(Kind::valueOf, Kind::name);
        Codec<SavedLine<S>> line = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("member").forGetter(SavedLine::member),
                kind.fieldOf("kind").forGetter(SavedLine::kind),
                subject.fieldOf("of").forGetter(SavedLine::subject),
                Codec.LONG.fieldOf("count").forGetter(SavedLine::count)
        ).apply(instance, SavedLine::new));
        Codec<SavedBucket<S>> bucket = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("start").forGetter(SavedBucket::start),
                Codec.BOOL.optionalFieldOf("day", false).forGetter(SavedBucket::day),
                line.listOf().fieldOf("lines").forGetter(SavedBucket::lines)
        ).apply(instance, SavedBucket::new));
        return bucket.listOf().xmap(HoardLedger::load, HoardLedger::save);
    }

    private static <S> HoardLedger<S> load(List<SavedBucket<S>> saved)
    {
        var ledger = new HoardLedger<S>();
        for (var bucket : saved)
        {
            var into = ledger.buckets.computeIfAbsent(bucket.start(), at -> new Bucket<>());
            into.day |= bucket.day();
            for (var line : bucket.lines())
                if (line.count() > 0)
                    into.members.computeIfAbsent(line.member(), id -> new LinkedHashMap<>()).merge(new Key<>(line.kind(), line.subject()), line.count(), Long::sum);
        }
        ledger.buckets.values().removeIf(bucket -> bucket.members.isEmpty());
        return ledger;
    }

    private List<SavedBucket<S>> save()
    {
        var saved = new ArrayList<SavedBucket<S>>();
        buckets.forEach((start, bucket) ->
        {
            var lines = new ArrayList<SavedLine<S>>();
            bucket.members.forEach((member, counts) -> counts.forEach((key, count) -> lines.add(new SavedLine<>(member, key.kind(), key.subject(), count))));
            saved.add(new SavedBucket<>(start, bucket.day, lines));
        });
        return saved;
    }
}
