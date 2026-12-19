package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A named arrangement of glyphs whose effect is more than the grammar gives: which glyphs it holds and which of them touch. Triggers are left out, since the
 * carrier supplies them. A rune answers as it when it holds just its glyphs, all joined into one piece on a slate of any size that holds them; the touches
 * are the arrangement its page shows and the table lays, a guide rather than a demand.
 */
public record Litany(Set<Glyph> glyphs, Set<Touch> touches)
{
    /**
     * Two glyphs sharing an edge, in a fixed order so a touch reads the same both ways.
     */
    public record Touch(Glyph first, Glyph second)
    {
        public static final Codec<Touch> CODEC = Glyph.CODEC.listOf(2, 2).xmap(pair -> Touch.of(pair.get(0), pair.get(1)),
                touch -> List.of(touch.first, touch.second));

        public static Touch of(Glyph one, Glyph other)
        {
            return one.index() <= other.index() ? new Touch(one, other) : new Touch(other, one);
        }
    }

    public static final Codec<Litany> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Glyph.CODEC.listOf().fieldOf("glyphs").forGetter(litany -> List.copyOf(litany.glyphs)),
            Touch.CODEC.listOf().optionalFieldOf("touches", List.of()).forGetter(litany -> List.copyOf(litany.touches))
    ).apply(instance, (glyphs, touches) -> new Litany(Set.copyOf(glyphs), Set.copyOf(touches))));

    public Litany
    {
        glyphs = Set.copyOf(glyphs);
        touches = Set.copyOf(touches);
    }

    /**
     * The arrangement a laid rune holds, for writing a litany down from an example.
     */
    public static Litany of(Rune rune)
    {
        var glyphs = new java.util.TreeSet<Glyph>();
        var touches = new HashSet<Touch>();
        var laid = arranged(rune);
        for (var placement : laid)
        {
            glyphs.add(placement.glyph());
            for (var other : laid)
                if (other != placement && placement.touches(other))
                    touches.add(Touch.of(placement.glyph(), other.glyph()));
        }
        return new Litany(glyphs, touches);
    }

    /**
     * Whether a rune is this litany: just its glyphs, on a slate of any size, each joined to the rest through glyphs it touches, however they lie. A rune
     * repeating a glyph never matches.
     */
    public boolean matches(Rune rune)
    {
        var laid = arranged(rune);
        if (laid.size() != glyphs.size())
            return false;
        if (!laid.stream().map(Rune.Placement::glyph).collect(java.util.stream.Collectors.toSet()).equals(glyphs))
            return false;
        return joined(laid);
    }

    /** Whether the glyphs laid make one piece, each reached from the first through glyphs sharing an edge. */
    private static boolean joined(List<Rune.Placement> laid)
    {
        if (laid.isEmpty())
            return true;
        var reached = new HashSet<Rune.Placement>();
        var frontier = new java.util.ArrayDeque<Rune.Placement>();
        reached.add(laid.getFirst());
        frontier.add(laid.getFirst());
        while (!frontier.isEmpty())
        {
            var next = frontier.poll();
            for (var other : laid)
                if (!reached.contains(other) && next.touches(other))
                {
                    reached.add(other);
                    frontier.add(other);
                }
        }
        return reached.size() == laid.size();
    }

    /** Whether the touches join every glyph into one piece, so the arrangement its page shows and the table lays answers. */
    public boolean touchesJoinAll()
    {
        if (glyphs.isEmpty())
            return true;
        var reached = new HashSet<Glyph>();
        var frontier = new java.util.ArrayDeque<Glyph>();
        var first = glyphs.iterator().next();
        reached.add(first);
        frontier.add(first);
        while (!frontier.isEmpty())
        {
            var next = frontier.poll();
            for (var touch : touches)
            {
                var other = touch.first() == next ? touch.second() : touch.second() == next ? touch.first() : null;
                if (other != null && glyphs.contains(other) && reached.add(other))
                    frontier.add(other);
            }
        }
        return reached.size() == glyphs.size();
    }

    public int weight()
    {
        return glyphs.stream().mapToInt(Glyph::weight).sum();
    }

    private static List<Rune.Placement> arranged(Rune rune)
    {
        return rune.placements().stream().filter(placement -> placement.glyph().role() != GlyphRole.TRIGGER).toList();
    }
}
