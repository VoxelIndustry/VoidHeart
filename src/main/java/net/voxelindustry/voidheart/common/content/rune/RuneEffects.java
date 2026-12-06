package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * What a rune does, from its element, its form and its tempers. Every element answers in every form; a rune that names a target only answers once laid in the
 * world, where blocks and items can be reached.
 */
public final class RuneEffects
{
    /**
     * A rune ready to act: its element's verb, the form that carries it, and the tempers that change how it behaves.
     */
    public record Cast(Glyph element, Glyph form, Set<Glyph> tempers)
    {
        public Cast
        {
            tempers = Set.copyOf(tempers);
        }

        public static Cast of(Glyph element, Glyph form, Glyph... tempers)
        {
            return new Cast(element, form, tempers.length == 0 ? Set.of() : EnumSet.of(tempers[0], tempers));
        }

        public boolean flies()
        {
            return form == Glyph.BOLT;
        }

        public boolean tempered(Glyph temper)
        {
            return tempers.contains(temper);
        }

        /**
         * Whether it acts around a point on everyone there, rather than on what it reaches: a Burst, a Ward or a Gullet.
         */
        /**
         * Whether landing on a creature deals damage there and then: Fiery and Suffering do, but not by Touch, which burns or bleeds over time, nor a Fiery
         * Ward, whose field burns later, nor a Suffering Burst or Ward, which bleed and feed on the creature rather than strike it.
         */
        public boolean damagesOnLanding()
        {
            if (form == Glyph.TOUCH)
                return false;
            if (element == Glyph.FIERY)
                return form != Glyph.WARD;
            return element == Glyph.SUFFERING && form != Glyph.WARD && form != Glyph.BURST;
        }

        public boolean spreads()
        {
            return form == Glyph.BURST || form == Glyph.WARD || form == Glyph.GULLET;
        }

        /**
         * Offering gives, and it never gives to its own user.
         */
        public boolean gives()
        {
            return element == Glyph.OFFERING;
        }
    }

    private RuneEffects()
    {
    }

    /**
     * The cast a rune makes on a carrier, or null when it doesn't read there or names a target, which only a rune laid in the world can reach.
     */
    public static @Nullable Cast resolve(Rune rune, RuneCarrier carrier)
    {
        if (!RuneGrammar.reads(rune, carrier) || !rune.of(GlyphRole.TARGET).isEmpty())
            return null;
        var element = rune.single(GlyphRole.ELEMENT).orElseThrow();
        var form = rune.single(GlyphRole.FORM).orElseThrow();
        var tempers = EnumSet.noneOf(Glyph.class);
        for (var temper : rune.of(GlyphRole.TEMPER))
            tempers.add(temper.glyph());
        return new Cast(element, form, tempers);
    }

    /**
     * The cast a rune laid in the world makes, which may name a target, or null when it doesn't read on the carrier. Hunger hungers only for the living, so it
     * never reads with a block or item target.
     */
    public static @Nullable Cast resolveLaid(Rune rune, RuneCarrier carrier)
    {
        if (rune.of(GlyphRole.TARGET).isEmpty())
            return resolve(rune, carrier);
        if (rune.has(Glyph.HUNGER))
            return null;
        return resolve(rune.without(rune.of(GlyphRole.TARGET).getFirst()), carrier);
    }

    /**
     * The element that undoes this one where their runes meet: Fiery and Stillness, Suffering and Offering, Contravoid and Void. Hunger stands outside the ley's
     * balance: nothing quenches it, and it quenches nothing.
     */
    public static @Nullable Glyph opposed(Glyph element)
    {
        return switch (element)
        {
            case HUNGER -> null;
            case FIERY -> Glyph.STILLNESS;
            case STILLNESS -> Glyph.FIERY;
            case SUFFERING -> Glyph.OFFERING;
            case OFFERING -> Glyph.SUFFERING;
            case CONTRAVOID -> Glyph.VOID;
            case VOID -> Glyph.CONTRAVOID;
            default -> throw new IllegalArgumentException(element + " is not an element");
        };
    }

    /**
     * Whether a rune acts on a creature it comes upon. Offering never gives to its own user. A rune that spreads over a place acts on everyone there, its user
     * included, and one that reaches acts on what it reaches, unless it is Clear: then harm spares the user and their allies, and an Offering gives only to them.
     *
     * @param user   whether the creature is the rune's own user
     * @param allied whether it stands with the user
     */
    public static boolean reaches(Cast cast, boolean clear, boolean user, boolean allied)
    {
        if (user)
            return !cast.gives() && cast.spreads() && !clear;
        if (!clear)
            return true;
        return cast.gives() == allied;
    }

    public static boolean quenches(Glyph one, Glyph other)
    {
        return one.role() == GlyphRole.ELEMENT && other.role() == GlyphRole.ELEMENT && opposed(one) == other;
    }
}
