package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * What Void-fed glebes draw to grow. Out in the world, a cell still growing or ripening draws void energy from the fields covering it every tick, and a
 * ripe Essence cell draws while it pours; in a pocket no field covers, growing cells pay Void essence from the pocket owner's reserve instead. Cells
 * are grouped by what their draw takes from, regrouped each time their planting steps, and a group whose draw was met over the step counts as fed on the
 * next one. Nothing is saved: a reloaded glebe asks again from nothing.
 */
final class GlebeVoidDraw
{
    private static final class Group
    {
        final BlockPos             at;
        final @Nullable UUID       pocket;
        /** Under a creative well when grouped: draws nothing, and is fed only while a well still covers it. */
        final boolean              well;
        final VoidDrawAccount      account = new VoidDrawAccount();
        final LongArrayList        cells   = new LongArrayList();
        int                        growing;
        int                        pouring;

        Group(BlockPos at, @Nullable UUID pocket, boolean well)
        {
            this.at = at;
            this.pocket = pocket;
            this.well = well;
        }
    }

    private final Int2ObjectOpenHashMap<List<Group>> byPlanting = new Int2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Group>      byCell     = new Long2ObjectOpenHashMap<>();
    private final Int2LongOpenHashMap                refreshed  = new Int2LongOpenHashMap();
    /** The key grouping every cell under a creative well, kept apart from the fields and reserves the rest draw on. */
    private static final Object WELL = new Object();

    /** Growth each pocket owner's reserve is owed in cell-ticks, short of a whole essence. */
    private final Object2LongOpenHashMap<UUID>       owed       = new Object2LongOpenHashMap<>();

    /** While set, cells count as fed wherever their draw could be met, without drawing: for stepping glebes at once for review. */
    private boolean probing;

    void probing(boolean probing)
    {
        this.probing = probing;
    }

    /**
     * Regroups a planting's cells after it stepped, given the ripe cells that wanted to pour essence on that step, fed or not, so a starved one keeps being
     * asked its draw and only pours again once that is met.
     */
    void refresh(ServerLevel level, Glebe glebe, Glebe.Planting planting, LongSet wanting)
    {
        forget(planting.id());
        if (planting.genome().expressed(Locus.FEED) != Allele.VOID)
            return;
        boolean inPocket = level.dimension() == VoidHeart.VOID_WORLD_KEY;
        var pockets = inPocket ? VoidPocketState.getVoidPocketState(level) : null;
        var groups = new HashMap<Object, Group>();
        for (long position : planting.cells())
        {
            var cell = glebe.cell(position);
            if (cell == null)
                continue;
            boolean growing = cell.age() < GlebeBalance.RIPE_STEPS;
            boolean pouring = !growing && wanting.contains(position);
            if (!growing && !pouring)
                continue;
            var pos = BlockPos.of(position);
            Object key;
            UUID owner = null;
            // A creative well feeds what it covers alone, whatever fields reach there too
            var pools = CreativeSources.wells(level).covers(pos) ? null : VoidEnergy.drawsFrom(level, pos);
            if (pools == null)
                key = WELL;
            else if (!pools.isEmpty())
                key = pools;
            else if (pockets != null && !pouring)
            {
                // A pocket no field covers pays its growth from the owner's reserve
                owner = pockets.ownerAt(pos).orElse(null);
                if (owner == null)
                    continue;
                key = owner;
            }
            else
                // Outside every field: nothing to draw, so the place alone decides
                continue;
            var found = owner;
            var group = groups.computeIfAbsent(key, any -> new Group(pos, found, any == WELL));
            if (growing)
                group.growing++;
            else
                group.pouring++;
            group.cells.add(position);
            byCell.put(position, group);
        }
        if (groups.isEmpty())
            return;
        byPlanting.put(planting.id(), new ArrayList<>(groups.values()));
        refreshed.put(planting.id(), level.getGameTime());
    }

    /** Draws a tick's worth for every group, letting go of plantings that are gone or stopped stepping. */
    void tick(ServerLevel level, Glebe glebe)
    {
        if (byPlanting.isEmpty())
            return;
        long now = level.getGameTime();
        var iterator = byPlanting.int2ObjectEntrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            int id = entry.getIntKey();
            if (glebe.planting(id) == null || now - refreshed.get(id) > 2L * GlebeBalance.STEP_TICKS)
            {
                unfile(entry.getValue());
                refreshed.remove(id);
                iterator.remove();
                continue;
            }
            for (var group : entry.getValue())
                draw(level, group);
        }
    }

    private void draw(ServerLevel level, Group group)
    {
        if (group.well)
            return;
        if (group.pocket != null)
        {
            long owing = owed.getLong(group.pocket) + group.growing;
            long due = VoidDrawAccount.due(owing);
            owed.put(group.pocket, owing - due * GlebeBalance.POCKET_VOID_TICKS);
            if (due > 0)
                group.account.record(due, PocketHoard.get(level.getServer()).of(group.pocket).extractEssence(EssenceRegistry.VOID, due));
            return;
        }
        long ask = group.growing * GlebeBalance.VOID_DRAW_PER_CELL + group.pouring * GlebeBalance.VOID_DRAW_POURING;
        // Never from a frame walking by: a glebe draws only on the fields standing round it
        group.account.record(ask, VoidEnergy.drawStanding(level, group.at, ask));
    }

    /** Whether a Void-fed cell at the position counts as fed: its group's draw was met, or with nothing asked of it, the place could give. */
    boolean met(ServerLevel level, long position)
    {
        var group = probing ? null : byCell.get(position);
        // A well taken away since the cell was grouped no longer feeds it, and nothing else was drawn for it meanwhile
        if (group != null && group.well)
            return CreativeSources.wells(level).covers(BlockPos.of(position));
        if (group != null && group.account.asked() > 0)
            return group.account.met(true);
        return couldGive(level, BlockPos.of(position));
    }

    private static boolean couldGive(ServerLevel level, BlockPos pos)
    {
        // Standing fields alone: a frame walking by is never drawn on, so it must not count either
        if (VoidEnergy.availableStanding(level, pos) > 0)
            return true;
        if (level.dimension() != VoidHeart.VOID_WORLD_KEY || !VoidEnergy.drawsFrom(level, pos).isEmpty())
            return false;
        return VoidPocketState.getVoidPocketState(level).ownerAt(pos)
                .map(owner -> PocketHoard.get(level.getServer()).of(owner).reserve().amountOf(EssenceRegistry.VOID) > 0).orElse(false);
    }

    private void forget(int planting)
    {
        var groups = byPlanting.remove(planting);
        if (groups != null)
            unfile(groups);
        refreshed.remove(planting);
    }

    private void unfile(List<Group> groups)
    {
        for (var group : groups)
        {
            for (int i = 0; i < group.cells.size(); i++)
                byCell.remove(group.cells.getLong(i), group);
        }
    }
}
