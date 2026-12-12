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

    private static final Long2ObjectOpenHashMap<List<RibPlan.Block>> SPIRES = new Long2ObjectOpenHashMap<>();

    /**
     * The spire a breach closes its ribcage into once it calls, from every rib it may grow.
     */
    public static synchronized List<RibPlan.Block> spire(Breach breach)
    {
        int ribs = breach.siege().maxRibs();
        long key = breach.node() * 31 + ribs;
        if (SPIRES.size() > MAX_KEPT)
            SPIRES.clear();
        return SPIRES.computeIfAbsent(key, k ->
        {
            var all = new java.util.ArrayList<List<RibPlan.Block>>();
            var tips = new java.util.ArrayList<int[]>();
            for (int rib = 0; rib < ribs; rib++)
            {
                var blocks = rib(breach, rib);
                all.add(blocks);
                var tip = blocks.getLast();
                tips.add(new int[] { tip.dx(), tip.dy(), tip.dz() });
            }
            return List.copyOf(SpirePlan.plan(tips, SpirePlan.ribKeys(all), breach.yaw()));
        });
    }

    /**
     * Whether a block, as an offset from the core, belongs to one of a breach's ribs above its mound.
     */
    public static synchronized boolean inRib(Breach breach, int rib, int dx, int dy, int dz)
    {
        int index = Math.clamp(rib, 0, InvasionBalance.RIBS - 1);
        long key = breach.node() * 31 + index;
        if (RIB_SETS.size() > MAX_KEPT)
            RIB_SETS.clear();
        var set = RIB_SETS.computeIfAbsent(key, k ->
        {
            var blocks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (var block : rib(breach, index))
                if (block.part() != RibPlan.Part.MOUND)
                    blocks.add(net.minecraft.core.BlockPos.asLong(block.dx(), block.dy(), block.dz()));
            return blocks;
        });
        return set.contains(net.minecraft.core.BlockPos.asLong(dx, dy, dz));
    }

    private static final Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.longs.LongOpenHashSet> RIB_SETS = new Long2ObjectOpenHashMap<>();

    public static synchronized FleshFront front(Breach breach)
    {
        if (FRONTS.size() > MAX_KEPT)
            FRONTS.clear();
        return FRONTS.computeIfAbsent(breach.node(), k -> FleshFront.of(breach.seed(), InvasionBalance.REACH_LAST));
    }

    /**
     * A nexus's front, seeded by where it stands.
     */
    public static synchronized FleshFront nexusFront(net.minecraft.core.BlockPos nexus)
    {
        if (NEXUS_FRONTS.size() > MAX_KEPT)
            NEXUS_FRONTS.clear();
        return NEXUS_FRONTS.computeIfAbsent(nexus.asLong(), k -> FleshFront.of(k * 0x9E3779B97F4A7C15L, InvasionBalance.NEXUS_RADIUS));
    }

    public static synchronized void clear()
    {
        RIBS.clear();
        RIB_SETS.clear();
        FRONTS.clear();
        NEXUS_FRONTS.clear();
        SPIRES.clear();
    }

    private static final Long2ObjectOpenHashMap<FleshFront> NEXUS_FRONTS = new Long2ObjectOpenHashMap<>();
}
