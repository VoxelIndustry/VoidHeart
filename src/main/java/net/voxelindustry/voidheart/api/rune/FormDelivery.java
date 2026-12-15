package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * How a form carries its rune. Each is one of VoidHeart's own forms, whose aiming, flight, reach, foresight and look an addon's form takes on, and every
 * element tells forms apart by it.
 */
@ApiStatus.Experimental
public enum FormDelivery
{
    /** Laid on what the user reaches by hand. */
    TOUCH,
    /** A bolt flying to what it strikes. */
    BOLT,
    /** A line striking all along it at once. */
    BEAM,
    /** A leap from creature to creature. */
    CHAIN,
    /** A spread over everything round a point. */
    BURST,
    /** A Burst whose throat drags everything it lands on inward. */
    GULLET,
    /** A field lying on the ground, pulsing on what stands inside. */
    WARD
}
