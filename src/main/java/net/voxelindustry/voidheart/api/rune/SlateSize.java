package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * How large a slate is, each a square grid unlocked by its own research.
 */
@ApiStatus.Experimental
public enum SlateSize
{
    /** Four cells a side. */
    LESSER,
    /** Five cells a side. */
    GREATER,
    /** Six cells a side. */
    SUPREME
}
