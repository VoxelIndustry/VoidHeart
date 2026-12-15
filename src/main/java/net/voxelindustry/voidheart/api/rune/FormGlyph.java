package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/**
 * An addon's form. Its {@link GlyphDefinition#delivery() delivery} carries it; it may stretch the rune as one more temper and amend what the element does.
 */
@ApiStatus.Experimental
public non-sealed interface FormGlyph extends GlyphBehaviour
{
    FormGlyph PLAIN = new FormGlyph()
    {
    };

    default Tempering temper(Tempering tempering)
    {
        return tempering;
    }

    /** What the rune does to one creature, given what its element does there. */
    default List<RuneEffect> amend(List<RuneEffect> effects)
    {
        return effects;
    }
}
