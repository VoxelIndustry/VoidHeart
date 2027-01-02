package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The waymarks of a level and which each leads on to. A road starts at a perch, may be joined by others, and never comes back on itself. Pure and unit
 * tested.
 */
public final class Roads
{
    /** How far apart two marks may stand. */
    public static final int REACH = 24;

    /** How a mark came to stand on a road. */
    public enum Laid
    {
        FOLLOWS,
        BETWEEN,
        /** Nothing stands near enough for it to follow. */
        ALONE
    }

    private final Set<BlockPos>           perches = new HashSet<>();
    private final Set<BlockPos>           marks   = new LinkedHashSet<>();
    private final Map<BlockPos, BlockPos> next    = new HashMap<>();

    public Roads()
    {
    }

    public Roads(Set<BlockPos> perches, Set<BlockPos> marks, Map<BlockPos, BlockPos> next)
    {
        this.perches.addAll(perches);
        this.marks.addAll(marks);
        next.forEach((from, to) ->
        {
            if (has(from) && this.marks.contains(to))
                this.next.put(from, to);
        });
    }

    public Set<BlockPos> perches()
    {
        return Set.copyOf(perches);
    }

    public Set<BlockPos> marks()
    {
        return Set.copyOf(marks);
    }

    public Map<BlockPos, BlockPos> links()
    {
        return Map.copyOf(next);
    }

    public boolean has(BlockPos node)
    {
        return perches.contains(node) || marks.contains(node);
    }

    public @Nullable BlockPos next(BlockPos node)
    {
        return next.get(node);
    }

    public @Nullable BlockPos before(BlockPos mark)
    {
        return next.entrySet().stream().filter(link -> link.getValue().equals(mark)).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    public static boolean near(BlockPos one, BlockPos other)
    {
        return one.distSqr(other) <= REACH * REACH;
    }

    public void addPerch(BlockPos perch)
    {
        perches.add(perch.immutable());
    }

    /** The mark or perch a new mark would follow: the one its player goes on from, or else the nearest that leads nowhere yet. */
    public @Nullable BlockPos follows(BlockPos mark, @Nullable BlockPos from)
    {
        if (from != null && has(from) && near(from, mark))
            return from;
        BlockPos nearest = null;
        for (var nodes : List.of(perches, marks))
            for (var node : nodes)
                if (!next.containsKey(node) && !node.equals(mark) && near(node, mark) && (nearest == null || node.distSqr(mark) < nearest.distSqr(mark)))
                    nearest = node;
        return nearest;
    }

    /** Stands a mark after another, and before the one that led on to if they are near enough. */
    public Laid add(BlockPos mark, @Nullable BlockPos from)
    {
        mark = mark.immutable();
        var after = follows(mark, from);
        marks.add(mark);
        if (after == null)
            return Laid.ALONE;
        var led = next.put(after, mark);
        if (led == null || !near(mark, led) || !join(mark, led))
            return Laid.FOLLOWS;
        return Laid.BETWEEN;
    }

    /** Has a mark or perch lead to a mark, unless they stand too far apart or that would lead the road back on itself. */
    public boolean join(BlockPos from, BlockPos to)
    {
        if (!has(from) || !marks.contains(to) || !near(from, to))
            return false;
        for (var at = to; at != null; at = next.get(at))
            if (at.equals(from))
                return false;
        next.put(from.immutable(), to.immutable());
        return true;
    }

    /** Takes a mark or a perch away. What led to it leads on past it, where that isn't too far. */
    public void remove(BlockPos node)
    {
        var led = next.remove(node);
        perches.remove(node);
        marks.remove(node);
        for (var link : Map.copyOf(next).entrySet())
            if (link.getValue().equals(node))
            {
                next.remove(link.getKey());
                if (led != null)
                    join(link.getKey(), led);
            }
    }

    /** Whether some perch's squads come by it. */
    public boolean walked(BlockPos mark)
    {
        for (var perch : perches)
            for (var at = perch; at != null; at = next.get(at))
                if (at.equals(mark))
                    return true;
        return false;
    }
}
