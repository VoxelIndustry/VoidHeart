package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Which blocks a rune on a face reaches by its form, apart from the game. A rune reaches out from every face of its square, each face's lane running
 * {@code length} blocks out. A Touch reaches the blocks in front of its faces, a Bolt the first it meets going out and a Beam several along each lane, until
 * a wall it can't act on; a Chain the like blocks joined to those in front. A Burst or Ward works the area before the rune, its square widened on every side,
 * one layer at a time: the nearest layer that holds anything it acts on, so a rune emptying what is before it reaches on into the next layer.
 */
public final class TargetReach
{
    private TargetReach()
    {
    }

    /**
     * As {@link #blocks(Glyph, List, Direction, Predicate, Predicate, BiPredicate, Set, int)} for a rune of one face, its lane as long as a line runs.
     */
    public static List<BlockPos> blocks(Glyph form, BlockPos front, Direction out, Predicate<BlockPos> acts, Predicate<BlockPos> walls,
                                        BiPredicate<BlockPos, BlockPos> alike, Set<BlockPos> own)
    {
        return blocks(form, List.of(front), out, acts, walls, alike, own, RuneBalance.TARGET_LINE_BLOCKS);
    }

    /**
     * @param fronts the block in front of each face of the rune, the first face's first
     * @param alike  whether a block is of a kind with the one before it, for a Chain
     * @param own    the blocks the rune lies on, which it never acts on
     * @param length how many blocks out a lane runs, and how many layers deep a Burst works
     */
    public static List<BlockPos> blocks(Glyph form, List<BlockPos> fronts, Direction out, Predicate<BlockPos> acts, Predicate<BlockPos> walls,
                                        BiPredicate<BlockPos, BlockPos> alike, Set<BlockPos> own, int length)
    {
        Predicate<BlockPos> reachable = pos -> !own.contains(pos) && acts.test(pos);
        return switch (form.delivery())
        {
            case TOUCH -> fronts.stream().filter(reachable).toList();
            case BOLT -> bolt(fronts, out, reachable, walls, length);
            case BEAM ->
            {
                var found = new LinkedHashSet<BlockPos>();
                for (var front : fronts)
                    found.addAll(line(front, out, reachable, walls, RuneBalance.TARGET_BEAM_BLOCKS, length));
                yield List.copyOf(found);
            }
            case CHAIN -> chain(fronts.stream().filter(reachable).toList(), reachable, alike);
            default -> layer(fronts, out, reachable, walls, length);
        };
    }

    /**
     * Which blocks a rune answering one upstream reaches from what that one touched, its own form spreading from there as from its own faces: a Touch
     * takes the touched blocks, a Chain the like blocks joined to them, a Bolt, Beam, Burst or Ward runs out from them the way the rune faces. From a block
     * the rune upstream emptied, a Chain starts at what lies beside it.
     */
    public static List<BlockPos> from(Glyph form, List<BlockPos> touched, Direction out, Predicate<BlockPos> acts, Predicate<BlockPos> walls,
                                      BiPredicate<BlockPos, BlockPos> alike, Set<BlockPos> own, int length)
    {
        if (touched.isEmpty())
            return List.of();
        Predicate<BlockPos> reachable = pos -> !own.contains(pos) && acts.test(pos);
        return switch (form.delivery())
        {
            case TOUCH -> touched.stream().distinct().filter(reachable).toList();
            case CHAIN ->
            {
                var starts = new LinkedHashSet<BlockPos>();
                for (var pos : touched)
                {
                    if (reachable.test(pos))
                        starts.add(pos);
                    else
                        for (var side : Direction.values())
                            if (reachable.test(pos.relative(side)))
                                starts.add(pos.relative(side));
                }
                yield chain(List.copyOf(starts), reachable, alike);
            }
            default -> blocks(form, touched.stream().distinct().toList(), out, acts, walls, alike, own, length);
        };
    }

    /** The nearest block any lane meets, the first face's on a tie. */
    private static List<BlockPos> bolt(List<BlockPos> fronts, Direction out, Predicate<BlockPos> reachable, Predicate<BlockPos> walls, int length)
    {
        BlockPos nearest = null;
        int nearestStep = Integer.MAX_VALUE;
        for (var front : fronts)
        {
            var hit = line(front, out, reachable, walls, 1, length);
            if (hit.isEmpty())
                continue;
            int step = Math.abs(hit.getFirst().get(out.getAxis()) - front.get(out.getAxis()));
            if (step < nearestStep)
            {
                nearest = hit.getFirst();
                nearestStep = step;
            }
        }
        return nearest == null ? List.of() : List.of(nearest);
    }

    private static List<BlockPos> line(BlockPos front, Direction out, Predicate<BlockPos> reachable, Predicate<BlockPos> walls, int most, int length)
    {
        var found = new ArrayList<BlockPos>();
        for (int step = 0; step < length && found.size() < most; step++)
        {
            var pos = front.relative(out, step);
            if (reachable.test(pos))
                found.add(pos);
            else if (walls.test(pos))
                break;
        }
        return found;
    }

    private static List<BlockPos> chain(List<BlockPos> starts, Predicate<BlockPos> reachable, BiPredicate<BlockPos, BlockPos> alike)
    {
        var found = new ArrayList<BlockPos>();
        var seen = new HashSet<BlockPos>(starts);
        var queue = new ArrayDeque<BlockPos>(starts);
        while (!queue.isEmpty() && found.size() < RuneBalance.TARGET_CHAIN_BLOCKS)
        {
            var pos = queue.poll();
            found.add(pos);
            for (var side : Direction.values())
            {
                var next = pos.relative(side);
                // Marked seen only once taken, so a block one start's kind turns away is still open to another start of its own kind
                if (!seen.contains(next) && reachable.test(next) && alike.test(pos, next))
                {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return found;
    }

    /**
     * The blocks it acts on in the nearest layer before the rune that holds any, the layer being the rune's square widened by the burst radius on every side,
     * nearest the middle first. A layer that is wall all across ends the reach.
     */
    private static List<BlockPos> layer(List<BlockPos> fronts, Direction out, Predicate<BlockPos> reachable, Predicate<BlockPos> walls, int length)
    {
        int radius = RuneBalance.TARGET_BURST_RADIUS;
        var axis = out.getAxis();
        var across = across(axis);
        int minA = Integer.MAX_VALUE, maxA = Integer.MIN_VALUE, minB = Integer.MAX_VALUE, maxB = Integer.MIN_VALUE;
        for (var front : fronts)
        {
            minA = Math.min(minA, front.get(across[0]));
            maxA = Math.max(maxA, front.get(across[0]));
            minB = Math.min(minB, front.get(across[1]));
            maxB = Math.max(maxB, front.get(across[1]));
        }
        double middleA = (minA + maxA) / 2.0;
        double middleB = (minB + maxB) / 2.0;
        int start = fronts.getFirst().get(axis);
        int toward = out.getAxisDirection().getStep();
        for (int step = 0; step < length; step++)
        {
            int depth = start + toward * step;
            var found = new ArrayList<BlockPos>();
            boolean walled = true;
            for (int a = minA - radius; a <= maxA + radius; a++)
                for (int b = minB - radius; b <= maxB + radius; b++)
                {
                    var pos = at(axis, depth, across, a, b);
                    if (reachable.test(pos))
                        found.add(pos);
                    else if (!walls.test(pos))
                        walled = false;
                }
            if (!found.isEmpty())
            {
                found.sort(Comparator.<BlockPos>comparingDouble(pos -> square(pos.get(across[0]) - middleA) + square(pos.get(across[1]) - middleB))
                        .thenComparing(Comparator.<BlockPos>naturalOrder()));
                return found;
            }
            if (walled)
                break;
        }
        return List.of();
    }

    private static double square(double value)
    {
        return value * value;
    }

    private static Direction.Axis[] across(Direction.Axis axis)
    {
        return switch (axis)
        {
            case X -> new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z};
            case Y -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z};
            case Z -> new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Y};
        };
    }

    private static BlockPos at(Direction.Axis axis, int depth, Direction.Axis[] across, int a, int b)
    {
        int[] coords = new int[3];
        coords[axis.ordinal()] = depth;
        coords[across[0].ordinal()] = a;
        coords[across[1].ordinal()] = b;
        return new BlockPos(coords[0], coords[1], coords[2]);
    }
}
