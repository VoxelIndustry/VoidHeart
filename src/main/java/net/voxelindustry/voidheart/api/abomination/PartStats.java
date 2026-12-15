package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

/**
 * How a part tunes a body's numbers, applied after its frame, blood, form, VoidHeart's own parts and its stops have set them.
 *
 * @param health    what its most health is multiplied by
 * @param damage    what its blows are multiplied by
 * @param speed     what its speed is multiplied by, on the ground, in the air and in water
 * @param armor     armor added
 * @param knockback knockback resistance added, the whole never past 1
 */
@ApiStatus.Experimental
public record PartStats(double health, double damage, double speed, double armor, double knockback)
{
    /** A part that changes no number. */
    public static final PartStats NONE = new PartStats(1, 1, 1, 0, 0);

    public PartStats
    {
        if (health <= 0 || damage <= 0 || speed <= 0)
            throw new IllegalArgumentException("A part's factors are above 0");
    }
}
