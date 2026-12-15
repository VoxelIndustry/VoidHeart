package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

/**
 * The area of a body's skin a box takes its look from. Every form's skin has each, so a part looks of a piece with the body whatever it is made of.
 */
@ApiStatus.Experimental
public enum BodyRegion
{
    /** The hide the torso and head wear. */
    HIDE,
    /** The legs' skin. */
    LIMB,
    /** The ridges and plates along a body's back. */
    TRIM,
    /** Horn, as the Horns part has. */
    HORN,
    /** Bone spines, as the Spines part has. */
    SPINE,
    /** Overlapping plates, as the Carapace part has. */
    CARAPACE
}
