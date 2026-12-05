package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * How a complex fires, worked out from the complex and its tracks alone so every client plays it alike: the rune that fires first lights its trigger glyph,
 * the light spreads from glyph to touching glyph a step at a time, and as each glyph lights, every edge leaving from it sends a message along its track to
 * the glyph it reaches in the next rune, which lights in turn and spreads on. Each glyph lights once, when the first light reaches it; edges carry light only
 * the way they point.
 *
 * @param glyphs for each node, the tick each of its glyphs lights, counted from the firing, or {@link Float#NaN} where light never reaches
 * @param sent   for each line, the tick its message leaves, or NaN if it never does
 * @param length for each line, the length of its track in blocks
 */
public record ComplexFiring(float[][] glyphs, float[] sent, float[] length)
{
    /** Ticks for light to pass from a glyph to one touching it. */
    public static final float GLYPH_STEP   = 4;
    /** Ticks a glyph takes to send a message once it lights. */
    public static final float SEND_DELAY   = 2;
    /** Blocks a message runs along a track each tick. */
    public static final float MESSAGE_SPEED = 0.2F;

    /** The tick a line's message reaches the rune it feeds, or NaN. */
    public float arrives(int line)
    {
        return sent[line] + length[line] / MESSAGE_SPEED;
    }

    /** The last tick anything happens. */
    public float end()
    {
        float end = 0;
        for (var node : glyphs)
            for (float at : node)
                if (!Float.isNaN(at))
                    end = Math.max(end, at);
        for (int line = 0; line < sent.length; line++)
            if (!Float.isNaN(sent[line]))
                end = Math.max(end, arrives(line));
        return end;
    }

    /**
     * @param tracks each line's track, as {@link EdgeTracks} lays them
     * @param start  the node that fires first
     */
    public static ComplexFiring of(LaidComplex complex, List<@Nullable List<LinePath.Point>> tracks, int start)
    {
        return of(complex, tracks, start, -1, true);
    }

    /**
     * @param tracks   each line's track, as {@link EdgeTracks} lays them
     * @param start    the node that fires
     * @param entry    the line whose message woke it, so its light starts at the glyph that message reaches, or -1 to start at its trigger
     * @param onward   whether the light runs on into the runes its messages reach; a laid complex fires one rune at a time, each waking the next as it acts
     */
    public static ComplexFiring of(LaidComplex complex, List<@Nullable List<LinePath.Point>> tracks, int start, int entry, boolean onward)
    {
        var nodes = complex.nodes();
        var glyphs = new float[nodes.size()][];
        for (int node = 0; node < nodes.size(); node++)
        {
            glyphs[node] = new float[nodes.get(node).rune().placements().size()];
            Arrays.fill(glyphs[node], Float.NaN);
        }
        var lines = complex.lines();
        var sent = new float[lines.size()];
        var length = new float[lines.size()];
        var leaves = new int[lines.size()];
        var reaches = new int[lines.size()];
        Arrays.fill(sent, Float.NaN);
        for (int line = 0; line < lines.size(); line++)
        {
            var track = tracks.get(line);
            var joined = lines.get(line);
            if (track == null || joined.from() < 0 || joined.to() < 0)
            {
                leaves[line] = -1;
                continue;
            }
            for (int p = 1; p < track.size(); p++)
                length[line] += (float) track.get(p).at().distanceTo(track.get(p - 1).at());
            leaves[line] = glyphAt(nodes.get(joined.from()), track.getFirst().at());
            reaches[line] = glyphAt(nodes.get(joined.to()), track.getLast().at());
        }
        if (start < 0 || start >= nodes.size() || glyphs[start].length == 0)
            return new ComplexFiring(glyphs, sent, length);

        // Earliest first, as light reaching a glyph by two ways keeps the sooner
        record Light(float at, int node, int glyph)
        {
        }
        var queue = new PriorityQueue<Light>((a, b) -> Float.compare(a.at(), b.at()));
        boolean entered = entry >= 0 && entry < lines.size() && lines.get(entry).to() == start && leaves[entry] >= 0;
        queue.add(new Light(0, start, entered ? reaches[entry] : first(nodes.get(start).rune())));
        while (!queue.isEmpty())
        {
            var light = queue.poll();
            if (!Float.isNaN(glyphs[light.node()][light.glyph()]))
                continue;
            glyphs[light.node()][light.glyph()] = light.at();
            var placements = nodes.get(light.node()).rune().placements();
            var lit = placements.get(light.glyph());
            for (int other = 0; other < placements.size(); other++)
                if (other != light.glyph() && Float.isNaN(glyphs[light.node()][other]) && lit.touches(placements.get(other)))
                    queue.add(new Light(light.at() + GLYPH_STEP, light.node(), other));
            for (int line = 0; line < lines.size(); line++)
                if (leaves[line] == light.glyph() && lines.get(line).from() == light.node() && Float.isNaN(sent[line]))
                {
                    sent[line] = light.at() + SEND_DELAY;
                    // A blank rune has no glyph for the message to light
                    if (onward && glyphs[lines.get(line).to()].length > 0)
                        queue.add(new Light(sent[line] + length[line] / MESSAGE_SPEED, lines.get(line).to(), reaches[line]));
                }
        }
        return new ComplexFiring(glyphs, sent, length);
    }

    /**
     * Several firings of one complex playing at once, as one: each glyph and each message keeps the latest light that has reached it by {@code now}, or
     * else the soonest still to come.
     *
     * @param starts the tick each firing started at, counted from the first
     * @param now    the tick to show, counted from the first
     */
    public static ComplexFiring merge(List<ComplexFiring> firings, float[] starts, float now)
    {
        var first = firings.getFirst();
        var glyphs = new float[first.glyphs.length][];
        for (int node = 0; node < glyphs.length; node++)
        {
            glyphs[node] = new float[first.glyphs[node].length];
            for (int g = 0; g < glyphs[node].length; g++)
            {
                int glyph = g;
                int at = node;
                glyphs[node][g] = pick(firings.size(), i -> firings.get(i).glyphs[at][glyph] + starts[i], now);
            }
        }
        var sent = new float[first.sent.length];
        for (int line = 0; line < sent.length; line++)
        {
            int at = line;
            sent[line] = pick(firings.size(), i -> firings.get(i).sent[at] + starts[i], now);
        }
        return new ComplexFiring(glyphs, sent, first.length);
    }

    private static float pick(int count, java.util.function.IntToDoubleFunction time, float now)
    {
        float past = Float.NaN;
        float coming = Float.NaN;
        for (int i = 0; i < count; i++)
        {
            float at = (float) time.applyAsDouble(i);
            if (Float.isNaN(at))
                continue;
            if (at <= now)
                past = Float.isNaN(past) ? at : Math.max(past, at);
            else
                coming = Float.isNaN(coming) ? at : Math.min(coming, at);
        }
        return Float.isNaN(past) ? coming : past;
    }

    /** The glyph a rune fires from: its trigger, or else its element, or else its first. */
    public static int first(Rune rune)
    {
        var placements = rune.placements();
        for (var role : List.of(GlyphRole.TRIGGER, GlyphRole.ELEMENT))
            for (int g = 0; g < placements.size(); g++)
                if (placements.get(g).glyph().role() == role)
                    return g;
        return 0;
    }

    /** The glyph whose rim lies nearest a point on a rune's face. */
    public static int glyphAt(LaidComplex.Node node, Vec3 point)
    {
        var square = NodeSquare.of(node);
        var cells = square.cells(point);
        var rims = PieceOutline.rims(node.rune());
        int best = 0;
        double nearest = Double.MAX_VALUE;
        for (int g = 0; g < rims.size(); g++)
        {
            if (rims.get(g).isEmpty())
                continue;
            double distance = PieceOutline.nearest(rims.get(g), cells).distance(cells);
            if (distance < nearest)
            {
                nearest = distance;
                best = g;
            }
        }
        return best;
    }
}
