package net.voxelindustry.voidheart.api.abomination;

import org.jetbrains.annotations.ApiStatus;

/**
 * How a form bends a body's numbers, as VoidHeart's own do: Flesh mends quickly and burns, Earth is slow, hits hard and gives way to magic, Metal is slow,
 * armoured and never mends. Applied over the frame's size and blood, before parts and stops.
 *
 * @param health        what its most health is multiplied by
 * @param damage        what its blows are multiplied by
 * @param speed         what its speed is multiplied by, on the ground, in the air and in water
 * @param armor         armor added
 * @param regen         the share of its most health it mends each second; VoidHeart's Flesh mends 0.015, Earth 0.006, Metal none
 * @param fireTaken     what fire's blows on it are multiplied by
 * @param magicTaken    what magic's blows on it are multiplied by
 * @param physicalTaken what every other blow on it is multiplied by
 */
@ApiStatus.Experimental
public record FormStats(double health, double damage, double speed, double armor, double regen, double fireTaken, double magicTaken, double physicalTaken)
{
    /** A form as plain as can be: every number left as the frame sets it, and no mending. */
    public static final FormStats PLAIN = new FormStats(1, 1, 1, 0, 0, 1, 1, 1);

    public FormStats
    {
        if (health <= 0 || damage <= 0 || speed <= 0)
            throw new IllegalArgumentException("A form's factors are above 0");
        if (regen < 0 || fireTaken < 0 || magicTaken < 0 || physicalTaken < 0)
            throw new IllegalArgumentException("A form's mending and blows taken are never below 0");
    }
}
