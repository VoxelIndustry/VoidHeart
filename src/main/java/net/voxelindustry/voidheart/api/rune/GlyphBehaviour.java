package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * What an addon's glyph does, by its role.
 */
@ApiStatus.Experimental
public sealed interface GlyphBehaviour permits ElementGlyph, FormGlyph, TemperGlyph
{
}
