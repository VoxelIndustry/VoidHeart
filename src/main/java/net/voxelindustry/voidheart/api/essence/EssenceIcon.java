package net.voxelindustry.voidheart.api.essence;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;

/**
 * A glyph drawn before an essence's name, from a font: an addon ships its own font, such as {@code assets/<namespace>/font/essences.json}, holding a bitmap
 * glyph at a private-use codepoint, and names that font and codepoint here.
 *
 * @param glyph the glyph's text, usually one private-use character
 * @param font  the font it is in
 */
@ApiStatus.Experimental
public record EssenceIcon(String glyph, Identifier font)
{
    /** The font VoidHeart's own essences' glyphs are in. */
    public static final Identifier DEFAULT_FONT = Identifier.withDefaultNamespace("default");

    public EssenceIcon
    {
        if (glyph.isEmpty())
            throw new IllegalArgumentException("An essence icon needs a glyph");
    }
}
