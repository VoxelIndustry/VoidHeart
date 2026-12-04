package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A named arrangement of glyphs whose effect is more than the grammar gives: which glyphs it holds and which of them touch. Triggers are left out, since the
 * carrier supplies them, so where each glyph lies and how it is turned don't matter, only its neighbours.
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
            return one.ordinal() <= other.ordinal() ? new Touch(one, other) : new Touch(other, one);
        }
    }

    public static final Codec<Litany> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Glyph.CODEC.listOf().fieldOf("glyphs").forGetter(litany -> List.copyOf(litany.glyphs)),
            Touch.CODEC.listOf().optionalFieldOf("touches", List.of()).forGetter(litany -> List.copyOf(litany.touches))
    ).apply(instance, (glyphs, touches) -> new Litany(EnumSet.copyOf(glyphs), Set.copyOf(touches))));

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
        var glyphs = EnumSet.noneOf(Glyph.class);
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
     * Whether a rune is this arrangement, in any rotation or place on its slate. A rune repeating a glyph never matches.
     */
    public boolean matches(Rune rune)
    {
        var laid = arranged(rune);
        if (laid.size() != glyphs.size())
            return false;
        var held = of(rune);
        return held.glyphs.equals(glyphs) && held.touches.equals(touches);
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
