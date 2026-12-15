package net.voxelindustry.voidheart.common.content.oil;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lets a coat lose at most one charge a tick to each attacker, so a sweep that catches several foes, or any blow landing on many at once, spends one.
 */
public final class OilSwings
{
    private static final int PRUNE_AT = 64;

    private final Map<UUID, Long>      lastSpent = new HashMap<>();
    private final Map<UUID, Lingering> lingering = new HashMap<>();

    /** A coat whose last charge a swing paid, still on the weapon for the rest of that swing. */
    private record Lingering(long tick, Object weapon, WeaponOil coating)
    {
    }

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

    /**
     * Notes that this attacker's swing at this tick paid the last charge of the coat on this weapon, so the other foes it catches still take the oil.
     */
    public void spentLast(UUID attacker, long tick, Object weapon, WeaponOil coating)
    {
        lingering.put(attacker, new Lingering(tick, weapon, coating));
        if (lingering.size() > PRUNE_AT)
            lingering.values().removeIf(left -> left.tick() < tick);
    }

    /**
     * @return the coat this very weapon lost its last charge of in this attacker's swing at this tick, or null once that swing is over
     */
    public @Nullable WeaponOil lingering(UUID attacker, long tick, Object weapon)
    {
        var left = lingering.get(attacker);
        return left != null && left.tick() == tick && left.weapon() == weapon ? left.coating() : null;
    }
}
