package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;

/**
 * What a rune does, from its element and its form. Only the casts built so far are named; any other rune reads but does not yet answer.
 */
public final class RuneEffects
{
    public enum Cast
    {
        /** Sets the creature touched alight. */
        FIERY_TOUCH(Glyph.FIERY, Glyph.TOUCH),
        /** A bolt that ignites and throws back what it strikes. */
        FIERY_BOLT(Glyph.FIERY, Glyph.BOLT),
        /** The creature touched can't jump or sprint for a while. */
        STILLNESS_TOUCH(Glyph.STILLNESS, Glyph.TOUCH),
        /** A bolt that pins what it strikes in place, briefly. */
        STILLNESS_BOLT(Glyph.STILLNESS, Glyph.BOLT);

        private final Glyph element;
        private final Glyph form;

        Cast(Glyph element, Glyph form)
        {
            this.element = element;
            this.form = form;
        }

        public Glyph element()
        {
            return element;
        }

        public Glyph form()
        {
            return form;
        }

        public boolean flies()
        {
            return form == Glyph.BOLT;
        }
    }

    private RuneEffects()
    {
    }

    /**
     * The cast a rune makes on a carrier, or null when it doesn't read there or its element and form have no effect yet.
     */
    public static @Nullable Cast resolve(Rune rune, RuneCarrier carrier)
    {
        if (!RuneGrammar.reads(rune, carrier))
            return null;
        var element = rune.single(GlyphRole.ELEMENT).orElse(null);
        var form = rune.single(GlyphRole.FORM).orElse(null);
        for (var cast : Cast.values())
            if (cast.element == element && cast.form == form)
                return cast;
        return null;
    }
}
