package net.voxelindustry.voidheart.api.rune;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What an addon gives to register a glyph, see {@link net.voxelindustry.voidheart.api.VoidHeartRegistrar#glyph}. Make one with {@link #element},
 * {@link #form}, {@link #temper} or {@link #trigger}.
 * <p>
 * Its name is the translation key {@code <namespace>.glyph.<path>}, its phrase in a rune's description {@code ….phrase}; an element says what it does in
 * {@code ….does}, a temper what it gives in {@code ….gives} and, if it costs something, {@code ….costs}. A glyph no research teaches is never known: teach it
 * by listing it in a research's {@code glyphs}.
 *
 * @param shape       the cells it covers on a slate, a row per string, {@code #} for a cell and {@code .} for none; it turns but never mirrors
 * @param weight      how much it weighs against its graver's bearable strain: VoidHeart's elements weigh 5, its forms 0 to 15, its triggers 0 to 5
 * @param habit       the crystal habit a temper is paid in; null for the other roles
 * @param delivery    how a form carries it; null for the other roles
 * @param counterpart the glyph of the same role this one doubles, which makes it profane: it corrupts its user each time its rune answers; null for a glyph
 *                    of the ley script
 * @param behaviour   what it does; null for a trigger
 */
@ApiStatus.Experimental
public record GlyphDefinition(GlyphRole role, List<String> shape, int weight, @Nullable TemperHabit habit, @Nullable FormDelivery delivery,
                              @Nullable Identifier counterpart, @Nullable GlyphBehaviour behaviour)
{
    public GlyphDefinition
    {
        shape = List.copyOf(shape);
        if (shape.isEmpty() || shape.stream().noneMatch(row -> row.indexOf('#') >= 0))
            throw new IllegalArgumentException("A glyph covers at least one cell");
        if (weight < 0)
            throw new IllegalArgumentException("A glyph's weight is never below 0");
    }

    public static GlyphDefinition element(int weight, ElementGlyph behaviour, String... shape)
    {
        return new GlyphDefinition(GlyphRole.ELEMENT, List.of(shape), weight, null, null, null, behaviour);
    }

    public static GlyphDefinition form(int weight, FormDelivery delivery, FormGlyph behaviour, String... shape)
    {
        return new GlyphDefinition(GlyphRole.FORM, List.of(shape), weight, null, delivery, null, behaviour);
    }

    public static GlyphDefinition temper(int weight, TemperHabit habit, TemperGlyph behaviour, String... shape)
    {
        return new GlyphDefinition(GlyphRole.TEMPER, List.of(shape), weight, habit, null, null, behaviour);
    }

    public static GlyphDefinition trigger(int weight, String... shape)
    {
        return new GlyphDefinition(GlyphRole.TRIGGER, List.of(shape), weight, null, null, null, null);
    }

    /** The same glyph, made profane as the double of {@code counterpart}. */
    public GlyphDefinition doubling(Identifier counterpart)
    {
        return new GlyphDefinition(role, shape, weight, habit, delivery, counterpart, behaviour);
    }
}
