package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * The part a glyph plays in a rune. A rune reads with one element, one form and one trigger, and any tempers. Targets, which turn a rune laid in the world
 * onto blocks or items, are VoidHeart's own.
 */
@ApiStatus.Experimental
public enum GlyphRole
{
    /** What the rune does to what it reaches. */
    ELEMENT,
    /** How it reaches. */
    FORM,
    /** When it answers. Only a rune carrier offering it sets it off. */
    TRIGGER,
    /** How it is stretched. */
    TEMPER
}
