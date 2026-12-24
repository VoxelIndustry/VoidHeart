package net.voxelindustry.voidheart.common.content.palatine.forge;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/**
 * The rings the forge master's blows send out along his floor, which whoever stands on it is struck by as one passes and whoever jumps isn't: one from each blow
 * that lands on the anvil or the floor, given by the tick of what he does that it starts at. The same for the rings drawn. Pure and unit tested.
 */
public record StrokeRings(int first, int every, int count)
{
    public static final StrokeRings NONE = new StrokeRings(0, 1, 0);
    private static final StrokeRings TEMPER = new StrokeRings(TEMPER_FIRST, TEMPER_EVERY, (TEMPER_TICKS - TEMPER_FIRST) / TEMPER_EVERY + 1);
    private static final StrokeRings STOMP  = new StrokeRings(STOMP_FIRST, STOMP_EVERY, STOMPS);
    private static final StrokeRings SMITE  = new StrokeRings(SMITE_LAND, 1, 1);

    public static StrokeRings of(ForgePhase phase)
    {
        return switch (phase)
        {
            case TEMPER -> TEMPER;
            case STOMP -> STOMP;
            case SMITE -> SMITE;
            default -> NONE;
        };
    }

    /** How far out a ring has run at a tick, or -1 before it starts and once it has run out. */
    public double front(int ring, double tick)
    {
        double far = (tick - first - ring * every) * RING_SPEED;
        return ring < 0 || ring >= count || far < 0 || far > RING_REACH ? -1 : far;
    }

    /** Whether a blow lands at a tick. */
    public boolean strikes(int tick)
    {
        return tick >= first && (tick - first) % every == 0 && (tick - first) / every < count;
    }

    /** Whether a ring passes over somebody so far out in the tick up to this one. */
    public boolean passes(int tick, double far)
    {
        for (int ring = 0; ring < count; ring++)
        {
            double now = (tick - first - ring * every) * RING_SPEED;
            if (now > 0 && now - RING_SPEED < far && now >= far && far <= RING_REACH)
                return true;
        }
        return false;
    }
}
