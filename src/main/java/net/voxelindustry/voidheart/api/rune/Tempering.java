package net.voxelindustry.voidheart.api.rune;

import org.jetbrains.annotations.ApiStatus;

/**
 * How a rune's tempers stretch it, each a factor of 1 when plain.
 *
 * @param strength   how hard it lands: harm, healing and pushes
 * @param duration   how long what it leaves lasts
 * @param range      how far it reaches and how wide it spreads
 * @param rest       how long its carrier rests between answers
 * @param speed      how fast a bolt flies
 * @param harms      false when Scoured: it only cleanses
 * @param spares     true when Clear: it spares its user and their allies
 * @param wrung      charge poured back for each point of harm
 * @param bites      whether it bites as Teeth does
 * @param corruption corruption its user takes each time it answers
 */
@ApiStatus.Experimental
public record Tempering(float strength, float duration, float range, float rest, float speed, boolean harms, boolean spares, float wrung, boolean bites,
                        int corruption)
{
    public static final Tempering PLAIN = new Tempering(1, 1, 1, 1, 1, true, false, 0, false, 0);

    public Tempering withStrength(float strength)
    {
        return new Tempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
    }

    public Tempering withDuration(float duration)
    {
        return new Tempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
    }

    public Tempering withRange(float range)
    {
        return new Tempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
    }

    public Tempering withRest(float rest)
    {
        return new Tempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
    }

    public Tempering withSpeed(float speed)
    {
        return new Tempering(strength, duration, range, rest, speed, harms, spares, wrung, bites, corruption);
    }

    /** Ticks stretched by its duration. */
    public int ticks(int ticks)
    {
        return Math.round(ticks * duration);
    }
}
