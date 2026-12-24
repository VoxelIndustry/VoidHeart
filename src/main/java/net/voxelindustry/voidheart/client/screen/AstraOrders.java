package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * The insights a screen sent to its astras or called back from them and the server has not answered yet, so that quick presses never spend one twice.
 * Each answer settles the insights of its press, since a snapshot may come while only some presses are counted in it.
 */
final class AstraOrders
{
    private final Map<Identifier, Integer> feeds       = new HashMap<>();
    private final Map<Identifier, Integer> withdrawals = new HashMap<>();

    void sent(Identifier constellation, int insights, boolean home)
    {
        (home ? withdrawals : feeds).merge(constellation, insights, Integer::sum);
    }

    void answered(Identifier constellation, int insights, boolean home)
    {
        (home ? withdrawals : feeds).computeIfPresent(constellation, (id, count) -> count > insights ? count - insights : null);
    }

    /** Insights on their way to any astra, all paid from the same lantern. */
    int feeding()
    {
        return feeds.values().stream().mapToInt(Integer::intValue).sum();
    }

    int feeding(Identifier constellation)
    {
        return feeds.getOrDefault(constellation, 0);
    }

    int withdrawing(Identifier constellation)
    {
        return withdrawals.getOrDefault(constellation, 0);
    }
}
