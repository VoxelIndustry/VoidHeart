package net.voxelindustry.voidheart.common.content.rune.behaviour;

import net.voxelindustry.voidheart.common.content.rune.RuneTempering;

/**
 * An addon's temper: how it stretches the rune, after the mod's own tempers have.
 */
public non-sealed interface TemperBehaviour extends GlyphBehaviour
{
    RuneTempering temper(RuneTempering tempering, boolean inVoid);

    /** The colour it is drawn in on a slate. */
    default int rgb()
    {
        return 0xB0B0B0;
    }
}
