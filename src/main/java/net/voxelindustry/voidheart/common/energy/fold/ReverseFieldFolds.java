package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridLedger;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every loaded Reverse Field Fold, and the feeds they make into the grids of the places their memories recorded. A fold reaches each azurium pylon and
 * lantern whose bundle lies within the recorded radius of the cradle the memory grew in, in that place's level, wherever the fold stands, and hands them
 * what they ask of its own field with no cap of its own.
 * <p>
 * A fold reaching into the grid it draws from leaves out the pylons joined by arcs to its own, which would only pass what it drew round again.
 */
public final class ReverseFieldFolds
{
    record Key(ResourceKey<Level> level, BlockPos pos)
    {
    }

    private static final Map<Key, ReverseFieldFoldTile> FOLDS = new HashMap<>();
    // When each fold last reported, in server ticks, so its rate is averaged over the ticks that passed even while game time stands still
    private static final Map<Key, Integer>              REPORTED = new HashMap<>();

    private ReverseFieldFolds()
    {
    }

    static void join(ServerLevel level, ReverseFieldFoldTile fold)
    {
        FOLDS.put(new Key(level.dimension(), fold.getBlockPos().immutable()), fold);
    }

    static void leave(ServerLevel level, ReverseFieldFoldTile fold)
    {
        var key = new Key(level.dimension(), fold.getBlockPos());
        if (FOLDS.remove(key, fold))
            REPORTED.remove(key);
    }

    public static void clear()
    {
        FOLDS.clear();
        REPORTED.clear();
    }

    /**
     * The feeds every fold makes into this level's grid, their pylons numbered by its current layout.
     */
    public static List<VoidGridLedger.Feed> feedsInto(ServerLevel level, VoidGridLedger ledger)
    {
        if (FOLDS.isEmpty())
            return List.of();
        var feeds = new ArrayList<VoidGridLedger.Feed>();
        for (var entry : FOLDS.entrySet())
        {
            var fold = entry.getValue();
            int[] pylons = reached(level, ledger, entry.getKey(), fold);
            if (pylons.length > 0)
                feeds.add(new VoidGridLedger.Feed(entry.getKey(), pylons, fold::draw));
        }
        return feeds;
    }

    /**
     * Tells each fold reaching this level what it reached and passed since the last display.
     */
    public static void display(ServerLevel level, VoidGridLedger ledger)
    {
        int tick = level.getServer().getTickCount();
        var layout = ledger.layout();
        for (var entry : FOLDS.entrySet())
        {
            var fold = entry.getValue();
            if (fold.isRemoved() || fold.target().map(target -> !target.dimension().equals(level.dimension())).orElse(true))
                continue;
            int[] pylons = reached(level, ledger, entry.getKey(), fold);
            var positions = new ArrayList<BlockPos>(pylons.length);
            for (int pylon : pylons)
                positions.add(layout.pylons().get(pylon).pos());
            Integer last = REPORTED.put(entry.getKey(), tick);
            int ticks = last == null ? VoidGridBalance.DISPLAY_TICKS : Math.max(1, tick - last);
            fold.report(positions, ledger.takeFeedTaken(entry.getKey()) / ticks, tick);
        }
    }

    private static int[] reached(ServerLevel level, VoidGridLedger ledger, Key key, ReverseFieldFoldTile fold)
    {
        if (fold.isRemoved())
            return new int[0];
        var target = fold.target().orElse(null);
        if (target == null || !target.dimension().equals(level.dimension()))
            return new int[0];
        var own = key.level().equals(level.dimension()) ? ledger.joinedByArcs(key.pos()) : new BitSet();
        return reachedPylons(ledger.layout(), target.center(), own);
    }

    /**
     * The pylons whose bundles lie within the recorded radius of the center, less those left out. Pure, so it is unit tested.
     */
    static int[] reachedPylons(GridLayout layout, BlockPos center, BitSet leftOut)
    {
        double reach = (double) CradleBalance.RECORD_RADIUS * CradleBalance.RECORD_RADIUS;
        var pylons = layout.pylons();
        var found = new int[pylons.size()];
        int count = 0;
        for (int i = 0; i < pylons.size(); i++)
            if (!leftOut.get(i) && pylons.get(i).bundle().distSqr(center) <= reach)
                found[count++] = i;
        return java.util.Arrays.copyOf(found, count);
    }
}
