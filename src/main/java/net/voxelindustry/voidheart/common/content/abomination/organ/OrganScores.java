package net.voxelindustry.voidheart.common.content.abomination.organ;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The written pieces frames play, read once from {@code data/<namespace>/voidheart/organ_score/<path>.json} inside the mods' own jars, never from a
 * datapack, so a client and its server always play the same notes. A score names its {@code pickup}, {@code bar} and {@code length} in thirty-seconds, its
 * own tempo as {@code ticks_a_quarter}, its {@code parts}, each a voice, the ranks it waits on, a shift in semitones and its notes in LilyPond's absolute
 * notation, one string a bar or a few, and its {@code ways}, each a list of spans {@code [from, to]} or {@code [from, to, hold]} of the written score; a
 * hymn takes the way whose tempo comes nearest the score's own.
 */
public final class OrganScores
{
    private record Line(OrganHymn.Voice voice, int fromRanks, int shift, List<String> notes)
    {
        static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.xmap(name -> OrganHymn.Voice.valueOf(name.toUpperCase(Locale.ROOT)), voice -> voice.name().toLowerCase(Locale.ROOT))
                        .fieldOf("voice").forGetter(Line::voice),
                Codec.INT.fieldOf("from_ranks").forGetter(Line::fromRanks),
                Codec.INT.fieldOf("shift").forGetter(Line::shift),
                Codec.STRING.listOf().fieldOf("notes").forGetter(Line::notes)
        ).apply(instance, Line::new));
    }

    private record Written(int pickup, int bar, int length, double ticksAQuarter, List<Line> parts, List<List<List<Integer>>> ways)
    {
        static final Codec<Written> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("pickup", 0).forGetter(Written::pickup),
                Codec.INT.fieldOf("bar").forGetter(Written::bar),
                Codec.INT.fieldOf("length").forGetter(Written::length),
                Codec.DOUBLE.fieldOf("ticks_a_quarter").forGetter(Written::ticksAQuarter),
                Line.CODEC.listOf().fieldOf("parts").forGetter(Written::parts),
                Codec.INT.listOf().listOf().listOf().fieldOf("ways").forGetter(Written::ways)
        ).apply(instance, Written::new));

        OrganScore score()
        {
            var lines = parts.stream().map(line -> new OrganScore.Part(line.voice(), line.fromRanks(), line.shift(), String.join("\n", line.notes()))).toList();
            var spans = ways.stream().map(way -> way.stream().map(Written::span).toList()).toList();
            return new OrganScore(pickup, bar, length, ticksAQuarter / (OrganScore.WHOLE / 4D), lines, spans);
        }

        private static OrganScore.Span span(List<Integer> span)
        {
            if (span.size() != 2 && span.size() != 3)
                throw new IllegalArgumentException("A span is [from, to] or [from, to, hold], not " + span);
            return new OrganScore.Span(span.get(0), span.get(1), span.size() == 3 ? span.get(2) : 0);
        }
    }

    private static final Map<Identifier, Optional<OrganScore>> SCORES = new ConcurrentHashMap<>();

    private OrganScores()
    {
    }

    /** The score of that id, or null if no mod ships one; a score that doesn't read throws, naming its file. */
    public static @Nullable OrganScore get(Identifier id)
    {
        return SCORES.computeIfAbsent(id, OrganScores::read).orElse(null);
    }

    public static String path(Identifier id)
    {
        return "data/" + id.getNamespace() + "/voidheart/organ_score/" + id.getPath() + ".json";
    }

    private static Optional<OrganScore> read(Identifier id)
    {
        var path = path(id);
        var stream = OrganScores.class.getClassLoader().getResourceAsStream(path);
        if (stream == null)
            return Optional.empty();
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8))
        {
            var written = Written.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(message -> new IllegalArgumentException(path + ": " + message));
            return Optional.of(written.score());
        }
        catch (IOException | RuntimeException exception)
        {
            throw new IllegalArgumentException("The organ score " + path + " doesn't read: " + exception.getMessage(), exception);
        }
    }
}
