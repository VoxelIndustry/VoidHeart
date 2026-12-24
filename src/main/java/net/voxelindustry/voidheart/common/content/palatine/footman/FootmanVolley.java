package net.voxelindustry.voidheart.common.content.palatine.footman;

import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;

/**
 * When the Footmen round one foe strike: all of them at once, their glaives going up on one beat and coming down on another, once enough of them have come
 * up or those there have waited long enough for the rest. Between two volleys all rest, which is when to break out or cut one down. Pure and unit tested.
 */
public final class FootmanVolley
{
    public enum Order
    {
        NONE,
        /** Glaives up. */
        RAISE,
        /** Glaives down: the blow lands. */
        LAND
    }

    private int waited, rest, raised;

    /**
     * One tick of the fight.
     *
     * @param ready how many could strike now
     * @param pressing how many are in the fight and will come up, those ready among them
     */
    public Order tick(int ready, int pressing)
    {
        if (raised > 0)
        {
            if (--raised > 0)
                return Order.NONE;
            rest = REST_TICKS;
            waited = 0;
            return Order.LAND;
        }
        if (rest > 0)
        {
            rest--;
            return Order.NONE;
        }
        if (ready == 0)
        {
            waited = 0;
            return Order.NONE;
        }
        if (ready < Math.min(pressing, RING) && ++waited < PATIENCE)
            return Order.NONE;
        raised = LAND_TICKS;
        return Order.RAISE;
    }

    public boolean isRaised()
    {
        return raised > 0;
    }
}
