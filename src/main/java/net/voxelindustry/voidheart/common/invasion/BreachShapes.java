package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.List;

/**
 * Each breach's ribs and front, worked out once from its seed and kept, since they never change.
 */
public final class BreachShapes
{
    private static final int MAX_KEPT = 256;

    private static final Long2ObjectOpenHashMap<List<RibPlan.Block>> RIBS  = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<FleshFront>          FRONTS = new Long2ObjectOpenHashMap<>();

    private BreachShapes()
    {
    }

    public static synchronized List<RibPlan.Block> rib(Breach breach, int rib)
    {
        int index = Math.clamp(rib, 0, InvasionBalance.RIBS - 1);
        long key = breach.node() * 31 + index;
        if (RIBS.size() > MAX_KEPT)
            RIBS.clear();
        return RIBS.computeIfAbsent(key, k -> List.copyOf(RibPlan.rib(index, breach.yaw(), breach.seed())));
    }

    public static synchronized FleshFront front(Breach breach)
    {
        if (FRONTS.size() > MAX_KEPT)
            FRONTS.clear();
        return FRONTS.computeIfAbsent(breach.node(), k -> FleshFront.of(breach.seed(), InvasionBalance.REACH_LAST));
    }

    public static synchronized void clear()
    {
        RIBS.clear();
        FRONTS.clear();
    }
}
