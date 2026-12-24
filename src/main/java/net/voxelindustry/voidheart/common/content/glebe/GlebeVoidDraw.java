package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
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
 * next one. What a root carries out of the fields to a cell is drawn where the root meets them, for every cell it serves, those in a field too poor to feed
 * them included: each cell's growth is drawn at one end or the other, never both. Nothing is saved: a reloaded glebe asks again from nothing.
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
        /** The cells it draws for that stand elsewhere, a root carrying the feed to them. */
        final LongArrayList        carried = new LongArrayList();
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
    /** Apart from {@link #byCell}, or a cell would count as fed by its own place and carry on by itself what a root brought it. */
    private final Long2ObjectOpenHashMap<Group>      byCarried  = new Long2ObjectOpenHashMap<>();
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
    void refresh(ServerLevel level, Glebe glebe, Glebe.Planting planting, GlebeGround ground, LongSet wanting)
    {
        // What their last draws came to, before they are let go of
        var before = byPlanting.getOrDefault(planting.id(), List.of());
        forget(planting.id());
        if (planting.genome().expressed(Locus.FEED) != Allele.VOID)
            return;
        int clump = glebe.bloomOf(planting.id()).length;
        boolean inPocket = level.dimension() == VoidHeart.VOID_WORLD_KEY;
        var pockets = inPocket ? VoidPocketState.getVoidPocketState(level) : null;
        var groups = new HashMap<Object, Group>();
        var starved = new LongOpenHashSet();
        var brought = new LongOpenHashSet();
        // Those of them the root's end left short
        var scanted = new LongOpenHashSet();
        for (var group : before)
        {
            if (!group.well && group.account.asked() > 0 && !group.account.met(true))
            {
                starved.addAll(group.cells);
                scanted.addAll(group.carried);
            }
            brought.addAll(group.carried);
        }
        // What each field would be asked a tick if it took all of those back at once
        var waiting = new Object2LongOpenHashMap<Object>();
        for (long position : brought)
        {
            var cell = glebe.cell(position);
            if (cell != null && cell.planting() == planting.id())
                waiting.addTo(pools(level, BlockPos.of(position)), asks(cell, wanting.contains(position), clump));
        }
        for (long position : planting.cells())
        {
            var cell = glebe.cell(position);
            if (cell == null)
                continue;
            boolean pouring = wanting.contains(position);
            if (asks(cell, pouring, clump) == 0)
                continue;
            var pos = BlockPos.of(position);
            UUID owner = null;
            var key = pools(level, pos);
            // A field that left it short, or gave out while a root fed it, only takes it back with plenty to give, or enough once the root leaves it short too
            boolean poor = key != null && key != WELL && (starved.contains(position)
                    || brought.contains(position) && VoidEnergy.availableStanding(level, pos)
                                                     < waiting.getLong(key) * (scanted.contains(position) ? 1 : GlebeBalance.VOID_PLENTY));
            long source = key != null && !poor ? Glebe.NOWHERE : glebe.carriedFrom(position, planting, ground);
            // A pocket no field covers pays its growth from the owner's reserve, unless that is spent and a root brings some
            if (key == null && pockets != null && !pouring)
            {
                owner = pockets.ownerAt(pos).orElse(null);
                if (source != Glebe.NOWHERE && !reserves(level, owner))
                    owner = null;
                key = owner;
            }
            boolean carried = (key == null || poor) && source != Glebe.NOWHERE;
            if (carried)
            {
                pos = BlockPos.of(source);
                key = pools(level, pos);
                // The root may come from a part of the pocket no field covers
                if (key == null && pockets != null && !pouring)
                    key = owner = pockets.ownerAt(pos).orElse(null);
            }
            // Outside every field: nothing to draw, so the place alone decides
            if (key == null)
                continue;
            var found = owner;
            var at = pos;
            var group = groups.computeIfAbsent(key, any -> new Group(at, found, any == WELL));
            if (pouring)
                group.pouring++;
            else
                group.growing++;
            (carried ? group.carried : group.cells).add(position);
            (carried ? byCarried : byCell).put(position, group);
        }
        if (groups.isEmpty())
            return;
        byPlanting.put(planting.id(), new ArrayList<>(groups.values()));
        refreshed.put(planting.id(), level.getGameTime());
    }

    /**
     * What a cell draws a tick, 0 for one with nothing left to do.
     *
     * @param pouring whether it wanted to pour essence on its last step
     * @param clump   how many cells its planting's bloom gathers: past sprouting they pour through it, and have no further to grow
     */
    static long asks(Glebe.Cell cell, boolean pouring, int clump)
    {
        if (pouring)
            return GlebeBalance.VOID_DRAW_POURING;
        return cell.age() < GlebeBalance.RIPE_STEPS && (cell.stage() == Glebe.Stage.SPROUT || clump == 0) ? GlebeBalance.VOID_DRAW_PER_CELL : 0;
    }

    /** What a cell there draws on: the fields covering it, or a creative well, which feeds what it covers alone whatever fields reach there too. */
    private static @Nullable Object pools(ServerLevel level, BlockPos pos)
    {
        if (CreativeSources.wells(level).covers(pos))
            return WELL;
        var pools = VoidEnergy.drawsFrom(level, pos);
        return pools.isEmpty() ? null : pools;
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

    /** Draws a tick's worth for a bower at work, from what feeds its Void-fed floor at the position, a pocket's reserve as so many growing cells would. */
    void drawFor(ServerLevel level, BlockPos at, VoidDrawAccount account)
    {
        var pools = pools(level, at);
        if (pools == WELL)
            return;
        if (pools != null)
        {
            account.record(GlebeBalance.BOWER_VOID_DRAW, VoidEnergy.drawStanding(level, at, GlebeBalance.BOWER_VOID_DRAW));
            return;
        }
        var owner = level.dimension() == VoidHeart.VOID_WORLD_KEY ? VoidPocketState.getVoidPocketState(level).ownerAt(at).orElse(null) : null;
        if (owner == null)
            return;
        long owing = owed.getLong(owner) + GlebeBalance.BOWER_VOID_DRAW / GlebeBalance.VOID_DRAW_PER_CELL;
        long due = VoidDrawAccount.due(owing);
        owed.put(owner, owing - due * GlebeBalance.POCKET_VOID_TICKS);
        if (due > 0)
            account.record(due, PocketHoard.get(level.getServer()).of(owner).extractEssence(EssenceRegistry.VOID, due));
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
        // What a root carries it is drawn at the root's end, however little its own field holds
        if (group == null && !probing && byCarried.containsKey(position))
            return false;
        return couldGive(level, BlockPos.of(position));
    }

    /** Whether the draw asked at the end of a root for a cell it carries the feed to is met, or with nothing asked yet, the place there could give. */
    boolean metFrom(ServerLevel level, long position, long source)
    {
        var group = probing ? null : byCarried.get(position);
        if (group != null && !group.well && group.account.asked() > 0)
            return group.account.met(true);
        // Its own field was asked for this step's growth, and nothing is drawn from the root's until the next
        if (group == null && !probing && byCell.containsKey(position))
            return false;
        return CreativeSources.wells(level).covers(BlockPos.of(source)) || couldGive(level, BlockPos.of(source));
    }

    private static boolean couldGive(ServerLevel level, BlockPos pos)
    {
        // Standing fields alone: a frame walking by is never drawn on, so it must not count either
        if (VoidEnergy.availableStanding(level, pos) > 0)
            return true;
        if (level.dimension() != VoidHeart.VOID_WORLD_KEY || !VoidEnergy.drawsFrom(level, pos).isEmpty())
            return false;
        return VoidPocketState.getVoidPocketState(level).ownerAt(pos).map(owner -> reserves(level, owner)).orElse(false);
    }

    private static boolean reserves(ServerLevel level, @Nullable UUID owner)
    {
        return owner != null && PocketHoard.get(level.getServer()).of(owner).reserve().amountOf(EssenceRegistry.VOID) > 0;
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
            for (int i = 0; i < group.carried.size(); i++)
                byCarried.remove(group.carried.getLong(i), group);
        }
    }
}
