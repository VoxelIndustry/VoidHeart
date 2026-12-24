package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.function.IntPredicate;

/**
 * What the habits of one side give each other where they grow over and beside one another, so a layered garden beats a single crop.
 * <p>
 * A root carries its feed along itself, up to {@link GlebeBalance#ROOT_CARRY} blocks from a cell the place itself feeds, and gives it to the next of its own
 * cells and to what grows over it. The dark is nothing to carry: that is what a canopy gives, everything under one counting as in the dark. A creeper binds
 * the cells beside it. All of them do from grown on, so reaping one leaves the storeys it holds up standing.
 * <p>
 * Only the place ever feeds a root's run, never another storey, so no two strains feed each other out of nothing.
 */
public final class GlebeStoreys
{
    /** Which habit lends a cell its feed. */
    public enum Lender
    {
        ROOT,
        CANOPY
    }

    /**
     * A feed lent to a cell the place doesn't feed.
     *
     * @param source where it comes from: the cell of the root's run the place feeds, or the canopy over it
     */
    record Lent(Lender by, long source)
    {
    }

    /** How far a root strain carries its feed: each cell it reaches, with the cell it comes from and the blocks it ran. */
    private record Run(Long2LongOpenHashMap sources, Long2IntOpenHashMap blocks)
    {
        static final Run NONE = new Run(new Long2LongOpenHashMap(), new Long2IntOpenHashMap());
    }

    private final Glebe                       glebe;
    /** The runs worked out since they were last forgotten, by lineage and feed, and the ground they were asked of. */
    private final Long2ObjectOpenHashMap<Run> runs = new Long2ObjectOpenHashMap<>();
    private       @Nullable GlebeGround       asked;

    GlebeStoreys(Glebe glebe)
    {
        this.glebe = glebe;
    }

    /** Has the runs worked out again when next asked for, now that a root or what feeds one may have changed. */
    void forget()
    {
        runs.clear();
        asked = null;
    }

    /**
     * What lends a feed to a cell of the habit at the position, or null when nothing of its side there does.
     *
     * @param lineage whose cell it is, or {@link Glebe#NONE} for one yet to be planted
     * @param side    whether a lineage is of the cell's side
     */
    @Nullable Lent lent(long position, Allele habit, int lineage, Allele feed, IntPredicate side, GlebeGround ground)
    {
        var lent = lender(position, habit, lineage, feed, side, ground);
        return lent == null || lent.by == Lender.ROOT && !ground.carries(lent.source, position, feed) ? null : lent;
    }

    /** What would lend a feed to a cell, whether or not enough of it comes through. */
    @Nullable Lent lender(long position, Allele habit, int lineage, Allele feed, IntPredicate side, GlebeGround ground)
    {
        if (feed == Allele.DARK)
        {
            for (int up = 1; up <= GlebeBalance.SHADE_DEPTH; up++)
            {
                long over = BlockPos.offset(position, 0, up, 0);
                if (gives(over, Allele.CANOPY, side) != null)
                    return new Lent(Lender.CANOPY, over);
            }
            return null;
        }
        if (habit == Allele.ROOT && lineage != Glebe.NONE)
        {
            long source = along(position, run(lineage, feed, ground));
            if (source != Glebe.NOWHERE)
                return new Lent(Lender.ROOT, source);
        }
        for (int down = 1; down <= GlebeBalance.ROOT_LENDS; down++)
        {
            long under = BlockPos.offset(position, 0, -down, 0);
            var root = gives(under, Allele.ROOT, side);
            if (root == null || root.genome().expressed(Locus.FEED) != feed)
                continue;
            var run = run(root.lineage(), feed, ground);
            if (run.blocks.containsKey(under) && ground.opens(under, position))
                return new Lent(Lender.ROOT, run.sources.get(under));
        }
        return null;
    }

    /** Whether a grown creeper of its side binds the cell at the position, as it does everything beside it but other creepers. */
    boolean bound(long position, Glebe.Planting held, GlebeGround ground)
    {
        if (held.genome().expressed(Locus.HABIT) == Allele.CREEPER)
            return false;
        for (var side : Glebe.SIDES)
        {
            if (gives(BlockPos.offset(position, side[0], side[1], side[2]), Allele.CREEPER, other -> ground.sameSide(held.lineage(), other)) != null)
                return true;
        }
        return false;
    }

    /** The strain of the cell at the position when it is of the habit, past sprouting and of the side; else null. */
    private Glebe.@Nullable Planting gives(long position, Allele habit, IntPredicate side)
    {
        var cell = glebe.cell(position);
        if (cell == null || cell.stage() == Glebe.Stage.SPROUT)
            return null;
        var planting = glebe.planting(cell.planting());
        return planting.genome().expressed(Locus.HABIT) == habit && side.test(planting.lineage()) ? planting : null;
    }

    /** Where the feed of a run comes to a cell of the same root from: its own place in the run, or the nearest it borders with way left to go. */
    private static long along(long position, Run run)
    {
        if (run.blocks.containsKey(position))
            return run.sources.get(position);
        long source = Glebe.NOWHERE;
        int least = GlebeBalance.ROOT_CARRY;
        for (var side : Glebe.BORDERS)
        {
            long beside = BlockPos.offset(position, side[0], side[1], side[2]);
            int ran = run.blocks.getOrDefault(beside, GlebeBalance.ROOT_CARRY);
            if (ran < least)
            {
                least = ran;
                source = run.sources.get(beside);
            }
        }
        return source;
    }

    /** The cells a root strain's feed reaches, for waking what grows over those it newly does. */
    LongOpenHashSet carrying(Glebe.Planting root, GlebeGround ground)
    {
        return new LongOpenHashSet(run(root.lineage(), root.genome().expressed(Locus.FEED), ground).blocks.keySet());
    }

    private Run run(int lineage, Allele feed, GlebeGround ground)
    {
        if (asked != ground)
        {
            runs.clear();
            asked = ground;
        }
        long key = (long) lineage << 32 | feed.index();
        var known = runs.get(key);
        if (known != null)
            return known;
        var run = work(lineage, feed, ground);
        runs.put(key, run);
        return run;
    }

    /** Runs the feed out from every cell the place gives it to at once, so each cell knows the nearest it comes from. */
    private Run work(int lineage, Allele feed, GlebeGround ground)
    {
        var carries = new LongOpenHashSet();
        for (var planting : glebe.standing())
        {
            if (planting.lineage() != lineage || planting.genome().expressed(Locus.HABIT) != Allele.ROOT || planting.genome().expressed(Locus.FEED) != feed)
                continue;
            for (long position : planting.cells())
            {
                if (glebe.cell(position).stage() != Glebe.Stage.SPROUT)
                    carries.add(position);
            }
        }
        if (carries.isEmpty())
            return Run.NONE;
        var run = new Run(new Long2LongOpenHashMap(), new Long2IntOpenHashMap());
        var reached = new LongArrayFIFOQueue();
        var sorted = carries.toLongArray();
        java.util.Arrays.sort(sorted);
        for (long position : sorted)
        {
            if (ground.fed(position, feed))
            {
                run.sources.put(position, position);
                run.blocks.put(position, 0);
                reached.enqueue(position);
            }
        }
        while (!reached.isEmpty())
        {
            long from = reached.dequeueLong();
            int next = run.blocks.get(from) + 1;
            if (next > GlebeBalance.ROOT_CARRY)
                break;
            for (var side : Glebe.BORDERS)
            {
                long to = BlockPos.offset(from, side[0], side[1], side[2]);
                if (!carries.contains(to) || run.blocks.containsKey(to))
                    continue;
                run.sources.put(to, run.sources.get(from));
                run.blocks.put(to, next);
                reached.enqueue(to);
            }
        }
        return run;
    }
}
