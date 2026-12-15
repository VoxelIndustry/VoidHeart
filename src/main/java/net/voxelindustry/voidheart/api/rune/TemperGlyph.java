package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * An addon's temper, stretching the rune after VoidHeart's own tempers.
 */
@ApiStatus.Experimental
public non-sealed interface TemperGlyph extends GlyphBehaviour
{
    /**
     * @param inVoid whether the rune acts in the void: a pocket, a dungeon or the Daedalus
     */
    Tempering temper(Tempering tempering, boolean inVoid);

    /** Its colour on a slate, as 0xRRGGBB. */
    default int rgb()
    {
        return 0xB0B0B0;
    }
}
