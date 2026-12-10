package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Finds what the research screen shows by the words of its names and texts. The index is built only from what the screen would show, so a search
 * finds nothing hidden, exactly as it finds nothing for a nonsense word. Text is folded for case and accents, and each query word must begin a word.
 */
public final class ResearchSearch
{
    public enum Kind
    {
        RESEARCH, CONSTELLATION, ITEM, LITANY
    }

    /**
     * @param body the text shown with it, already concealed as the screen conceals it, or empty
     */
    public record Entry(Kind kind, Identifier id, String name, String body)
    {
    }

    /** How well a hit matches, best first. */
    public enum Rank
    {
        EXACT, NAME_PREFIX, NAME_WORDS, BODY
    }

    /**
     * @param matchStart where the first query word starts in the body, for a body hit, or -1
     * @param matchEnd   where it ends
     */
    public record Hit(Entry entry, Rank rank, int matchStart, int matchEnd)
    {
        /**
         * A short span of the body around the match, cut at word boundaries, and where the match falls in it.
         */
        public Excerpt excerpt(int room)
        {
            var body = entry.body();
            if (matchStart < 0)
                return new Excerpt("", -1, -1);
            int before = Math.max(0, (room - (matchEnd - matchStart)) / 3);
            int start = Math.max(0, matchStart - before);
            if (start > 0)
            {
                int space = body.indexOf(' ', start);
                start = space >= 0 && space < matchStart ? space + 1 : start;
            }
            int end = Math.min(body.length(), start + room);
            if (end < body.length())
            {
                int space = body.lastIndexOf(' ', end);
                end = space > matchEnd ? space : Math.max(end, matchEnd);
            }
            var text = body.substring(start, end).replace('\n', ' ');
            String lead = start > 0 ? "…" : "";
            String tail = end < body.length() ? "…" : "";
            return new Excerpt(lead + text + tail, lead.length() + matchStart - start, lead.length() + matchEnd - start);
        }
    }

    public record Excerpt(String text, int matchStart, int matchEnd)
    {
    }

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private final List<Entry>    entries;
    private final List<String>   names;
    private final List<String>   bodies;

    public ResearchSearch(List<Entry> entries)
    {
        this.entries = List.copyOf(entries);
        names = this.entries.stream().map(entry -> fold(entry.name())).toList();
        bodies = this.entries.stream().map(entry -> fold(entry.body())).toList();
    }

    /** Every name that may be found, as written. */
    public List<String> entryNames()
    {
        return entries.stream().map(Entry::name).toList();
    }

    public int size()
    {
        return entries.size();
    }

    /**
     * Folds case and accents one character at a time, so every index in the folded text is the same in the original.
     */
    public static String fold(String text)
    {
        var folded = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++)
        {
            char c = text.charAt(i);
            if (c < 0x80)
            {
                folded.append(Character.toLowerCase(c));
                continue;
            }
            var bare = MARKS.matcher(Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
            folded.append(bare.length() == 1 ? bare.charAt(0) : Character.toLowerCase(c));
        }
        return folded.toString();
    }

    /** The words of a folded query: runs of letters and digits. */
    static List<String> words(String folded)
    {
        var words = new ArrayList<String>();
        int start = -1;
        for (int i = 0; i <= folded.length(); i++)
        {
            boolean inWord = i < folded.length() && Character.isLetterOrDigit(folded.charAt(i));
            if (inWord && start < 0)
                start = i;
            else if (!inWord && start >= 0)
            {
                words.add(folded.substring(start, i));
                start = -1;
            }
        }
        return words;
    }

    /**
     * Where a word of the text begins with the query word, or -1.
     */
    static int wordStartingWith(String text, String word)
    {
        int from = 0;
        while (true)
        {
            int at = text.indexOf(word, from);
            if (at < 0)
                return -1;
            if (at == 0 || !Character.isLetterOrDigit(text.charAt(at - 1)))
                return at;
            from = at + 1;
        }
    }

    private static boolean allBegin(String text, List<String> words)
    {
        return words.stream().allMatch(word -> wordStartingWith(text, word) >= 0);
    }

    /**
     * The best hits for a query, at most a limit of them: exact names, then names it begins, then names holding each word, then texts holding each word.
     * Ties go by kind, then by name.
     */
    public List<Hit> search(String query, int limit)
    {
        var words = words(fold(query));
        if (words.isEmpty())
            return List.of();
        var joined = String.join(" ", words);

        var hits = new ArrayList<Hit>();
        for (int i = 0; i < entries.size(); i++)
        {
            var name = names.get(i);
            var nameWords = String.join(" ", words(name));
            if (nameWords.equals(joined))
                hits.add(new Hit(entries.get(i), Rank.EXACT, -1, -1));
            else if (nameWords.startsWith(joined))
                hits.add(new Hit(entries.get(i), Rank.NAME_PREFIX, -1, -1));
            else if (allBegin(name, words))
                hits.add(new Hit(entries.get(i), Rank.NAME_WORDS, -1, -1));
            else if (allBegin(bodies.get(i), words))
            {
                int at = wordStartingWith(bodies.get(i), words.getFirst());
                hits.add(new Hit(entries.get(i), Rank.BODY, at, at + words.getFirst().length()));
            }
        }
        hits.sort(Comparator.comparing(Hit::rank).thenComparing(hit -> hit.entry().kind()).thenComparing(hit -> fold(hit.entry().name()))
                .thenComparing(hit -> hit.entry().id()));
        return hits.size() > limit ? List.copyOf(hits.subList(0, limit)) : hits;
    }
}
