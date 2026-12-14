package net.voxelindustry.voidheart.common.content.oil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lets a coat lose at most one charge a tick to each attacker, so a sweep that catches several foes, or any blow landing on many at once, spends one.
 */
public final class OilSwings
{
    private static final int PRUNE_AT = 64;

    private final Map<UUID, Long> lastSpent = new HashMap<>();

    /**
     * @return whether a hit this attacker landed at this tick spends a charge, true for the first of the tick only
     */
    public boolean spends(UUID attacker, long tick)
    {
        Long last = lastSpent.put(attacker, tick);
        if (lastSpent.size() > PRUNE_AT)
            lastSpent.values().removeIf(spent -> spent < tick);
        return last == null || last != tick;
    }
}
