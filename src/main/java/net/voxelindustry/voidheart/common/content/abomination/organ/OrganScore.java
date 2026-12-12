package net.voxelindustry.voidheart.common.content.abomination.organ;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A written piece the organ plays instead of a seeded hymn, in LilyPond's absolute notation: {@code c'} is middle C, {@code fis} and {@code bes} sharp
 * and flat, a duration follows each pitch or rest, a {@code ~} holds the note tied over to it without striking it again, and a {@code |} bar line is
 * checked. Each way of playing it is a list of spans of the written score, and a hymn takes the way whose tempo comes nearest the piece's own.
 */
public final class OrganScore
{
    /** In thirty-seconds, the unit of every position here. */
    public static final int WHOLE = 32;

    private static final Pattern TOKEN = Pattern.compile("(~?)([a-g](?:is|es)*)([',]*)(\\d+)(\\.*)(?:\\*(\\d+))?|r(\\d+)(\\.*)(?:\\*(\\d+))?|\\|");
    private static final int[]   STEPS = { 9, 11, 0, 2, 4, 5, 7 };

    /** A line of the piece, sounding once {@code fromRanks} ranks stand, moved {@code shift} semitones from where it is written. */
    public record Part(OrganHymn.Voice voice, int fromRanks, int shift, String notes)
    {
    }

    /** The notes struck from {@code from} up to {@code to} of the written score, then {@code hold} thirty-seconds to let the last ring. */
    public record Span(int from, int to, int hold)
    {
        public Span(int from, int to)
        {
            this(from, to, 0);
        }

        int length()
        {
            return to - from + hold;
        }
    }

    /** A note struck at {@code at} and held {@code length}, through the notes tied over to it. */
    record Struck(int at, int length, OrganHymn.Voice voice, int fromRanks, int semitone)
    {
    }

    private final List<Struck>     struck;
    private final List<List<Span>> ways;
    private final double           ticksPerUnit;

    /** {@code pickup} and {@code bar} are in thirty-seconds, {@code ticksPerUnit} the piece's own tempo in ticks a thirty-second. */
    public OrganScore(int pickup, int bar, int length, double ticksPerUnit, List<Part> parts, List<List<Span>> ways)
    {
        this.ticksPerUnit = ticksPerUnit;
        this.ways = List.copyOf(ways);
        var notes = new ArrayList<Struck>();
        for (var part : parts)
            read(part, pickup, bar, length, notes);
        notes.sort(Comparator.comparingInt(Struck::at));
        struck = List.copyOf(notes);
    }

    private static void read(Part part, int pickup, int bar, int length, List<Struck> into)
    {
        var matcher = TOKEN.matcher(part.notes());
        int at = 0;
        int end = 0;
        int held = -1;
        while (matcher.find())
        {
            if (!part.notes().substring(end, matcher.start()).isBlank())
                throw new IllegalArgumentException("Unread notation before " + at + ": " + part.notes().substring(end, matcher.start()));
            end = matcher.end();
            if (matcher.group().equals("|"))
            {
                if ((at - pickup) % bar != 0)
                    throw new IllegalArgumentException("Bar line at " + at + " in " + part.voice());
                continue;
            }
            if (matcher.group(2) == null)
            {
                at += duration(matcher.group(7), matcher.group(8), matcher.group(9));
                held = -1;
                continue;
            }
            int lasts = duration(matcher.group(4), matcher.group(5), matcher.group(6));
            if (matcher.group(1).isEmpty())
            {
                into.add(new Struck(at, lasts, part.voice(), part.fromRanks(), semitone(part, midi(matcher.group(2), matcher.group(3)))));
                held = into.size() - 1;
            }
            else if (held >= 0)
            {
                var tied = into.get(held);
                into.set(held, new Struck(tied.at(), tied.length() + lasts, tied.voice(), tied.fromRanks(), tied.semitone()));
            }
            at += lasts;
        }
        if (!part.notes().substring(end).isBlank() || at != length)
            throw new IllegalArgumentException(part.voice() + " line runs " + at + " of " + length);
    }

    private static int duration(String value, String dots, String times)
    {
        int base = WHOLE / Integer.parseInt(value);
        int length = base;
        for (int dot = 0; dot < dots.length(); dot++)
            length += base >> dot + 1;
        return length * (times == null ? 1 : Integer.parseInt(times));
    }

    /** A written pitch as a MIDI note, {@code c'} being 60. */
    static int midi(String name, String octaves)
    {
        int pitch = 48 + STEPS[name.charAt(0) - 'a'];
        for (int at = 1; at < name.length(); at += 2)
            pitch += name.startsWith("is", at) ? 1 : -1;
        for (char mark : octaves.toCharArray())
            pitch += mark == '\'' ? 12 : -12;
        return pitch;
    }

    /** A note's place in its voice's two octaves, folded in by octaves where the shifted line would leave them. */
    private static int semitone(Part part, int midi)
    {
        int semitone = midi + part.shift() - part.voice().lowestMidi();
        while (semitone < 0)
            semitone += 12;
        while (semitone > 24)
            semitone -= 12;
        return semitone;
    }

    /** The way of playing it whose tempo, stretched over this many ticks, comes nearest its own. */
    List<Span> wayFor(int total)
    {
        return ways.stream().min(Comparator.comparingDouble(way -> Math.abs((double) total / length(way) - ticksPerUnit))).orElseThrow();
    }

    static int length(List<Span> way)
    {
        return way.stream().mapToInt(Span::length).sum();
    }

    /** The notes struck on this tick of a hymn lasting {@code total} ticks, held no further than their span, lines needing more ranks left out. */
    public List<OrganHymn.Note> at(int tick, int total, int ranks)
    {
        if (tick < 0 || tick >= total)
            return List.of();
        var way = wayFor(total);
        int length = length(way);
        var notes = new ArrayList<OrganHymn.Note>();
        int played = 0;
        for (var span : way)
        {
            for (var note : struck)
                if (note.at() >= span.from() && note.at() < span.to() && ranks >= note.fromRanks()
                        && (int) ((long) (played + note.at() - span.from()) * total / length) == tick)
                {
                    int end = Math.min(note.at() + note.length(), span.to());
                    int released = played + end - span.from() + (end == span.to() ? span.hold() : 0);
                    notes.add(new OrganHymn.Note(note.voice(), note.semitone(), Math.max(1, (int) ((long) released * total / length) - tick)));
                }
            played += span.length();
        }
        return notes;
    }
}
