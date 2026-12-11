package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The way a round banked off the Underway's iron goes: stonework swallows it, iron throws it on. Found by mirroring the target across the iron faces
 * near the line, once or twice, and keeping the shortest way whose bends all land on iron and whose legs all pass through open air; flown by marching
 * through the blocks and turning back on the axis of each iron face it meets.
 * <p>
 * Both work on blocks of three kinds only, so a way found is the way flown as long as nothing changed between.
 */
public final class RicochetPath
{
    public enum Kind
    {
        OPEN, STONE, IRON
    }

    /** What stands at a block. */
    @FunctionalInterface
    public interface Grid
    {
        Kind at(int x, int y, int z);
    }

    /**
     * Where a round glances: the point on the face, the axis the face lies across (0 x, 1 y, 2 z), the way it faces (1 or -1, toward the open block), and
     * the iron block itself.
     */
    public record Glance(Vec3 at, int axis, int sign, int x, int y, int z)
    {
    }

    /** A way from a muzzle to a target, bending at its glances. */
    public record Path(Vec3 from, List<Glance> glances, Vec3 to)
    {
        public List<Vec3> points()
        {
            var points = new ArrayList<Vec3>(glances.size() + 2);
            points.add(from);
            for (var glance : glances)
                points.add(glance.at());
            points.add(to);
            return points;
        }

        public double length()
        {
            var points = points();
            double length = 0;
            for (int i = 1; i < points.size(); i++)
                length += points.get(i - 1).distanceTo(points.get(i));
            return length;
        }

        /** @return the way it leaves the muzzle */
        public Vec3 heading()
        {
            return (glances.isEmpty() ? to : glances.getFirst().at()).subtract(from).normalize();
        }
    }

    /**
     * A round's flight: the points it passed, from its muzzle through its glances to where it stopped, and the block it stopped against, or null when it
     * flew its whole range.
     */
    public record Flight(List<Vec3> points, List<Glance> glances, int @Nullable [] struck, Kind struckKind)
    {
        public Vec3 end()
        {
            return points.getLast();
        }
    }

    /** How near a bend may come to the edge of its face before the block beside must be iron too, so the round can't slip past a corner. */
    static final double EDGE = 0.08;
    /** How near two crossings along a ray count as one, where it passes through an edge. */
    private static final double TIE = 1.0E-9;
    /** How far short of a face a leg's check stops, so it doesn't count the face's own block. */
    private static final double SHORT = 0.02;
    /** How far across and up past the lines between muzzle and targets iron faces are looked for. */
    private static final int AROUND = 8;
    private static final int AROUND_UP = 5;

    private RicochetPath()
    {
    }

    /** A plane of iron faces: across which axis, at which coordinate, facing which way. */
    private record Plane(int axis, int at, int sign)
    {
    }

    /**
     * @param glances how many times at most it may glance
     * @param range   how long the whole way may be
     * @return the way with the fewest glances, and among those the shortest, or null when there is none
     */
    public static @Nullable Path find(Grid grid, Vec3 from, Vec3 to, int glances, double range)
    {
        return find(grid, from, List.of(to), glances, range);
    }

    /**
     * @param targets the points it may aim at, such as a body's middle, head and knees
     * @return the way to any of them with the fewest glances, and among those the shortest, or null when there is none
     */
    public static @Nullable Path find(Grid grid, Vec3 from, List<Vec3> targets, int glances, double range)
    {
        var near = targets.stream().filter(to -> from.distanceTo(to) <= range).toList();
        if (near.isEmpty())
            return null;
        Path best = null;
        for (var to : near)
        {
            if (isClear(grid, from, to))
                best = shorter(best, new Path(from, List.of(), to));
        }
        if (best != null || glances <= 0)
            return best;
        var planes = planes(grid, from, near, range);
        for (var to : near)
        {
            for (var plane : planes)
                best = shorter(best, once(grid, from, to, plane), range);
        }
        if (best != null || glances == 1)
            return best;
        for (var to : near)
        {
            for (var first : planes)
            {
                for (var second : planes)
                {
                    if (!first.equals(second))
                        best = shorter(best, twice(grid, from, to, first, second), range);
                }
            }
        }
        return best;
    }

    private static Path shorter(@Nullable Path best, Path path)
    {
        return best == null || path.length() < best.length() ? path : best;
    }

    private static @Nullable Path shorter(@Nullable Path best, @Nullable Path path, double range)
    {
        return path == null || path.length() > range ? best : shorter(best, path);
    }

    private static @Nullable Path once(Grid grid, Vec3 from, Vec3 to, Plane plane)
    {
        var bend = bend(from, mirror(to, plane), plane);
        if (bend == null || !onOpenSide(to, plane))
            return null;
        var glance = glance(grid, bend, plane);
        if (glance == null || !isClear(grid, from, bend) || !isClear(grid, bend, to))
            return null;
        return new Path(from, List.of(glance), to);
    }

    private static @Nullable Path twice(Grid grid, Vec3 from, Vec3 to, Plane first, Plane second)
    {
        // Unfolded, the way is straight: to the target seen in the second plane, seen again in the first
        var seen = mirror(to, second);
        if (!onOpenSide(seen, first) || !onOpenSide(to, second))
            return null;
        var bend = bend(from, mirror(seen, first), first);
        if (bend == null)
            return null;
        var next = bend(bend, seen, second);
        if (next == null)
            return null;
        var glance = glance(grid, bend, first);
        var nextGlance = glance == null ? null : glance(grid, next, second);
        if (nextGlance == null || !isClear(grid, from, bend) || !isClear(grid, bend, next) || !isClear(grid, next, to))
            return null;
        return new Path(from, List.of(glance, nextGlance), to);
    }

    /** @return where the line from a point to the image of its end crosses a plane, both lying on its open side and its image beyond, or null */
    private static @Nullable Vec3 bend(Vec3 from, Vec3 image, Plane plane)
    {
        if (!onOpenSide(from, plane))
            return null;
        double start = get(from, plane.axis()) - plane.at();
        double end = get(image, plane.axis()) - plane.at();
        if (start * end >= 0)
            return null;
        double t = start / (start - end);
        var bend = from.add(image.subtract(from).scale(t));
        // Set exactly on its plane, so the block it lands on is found without rounding
        return with(bend, plane.axis(), plane.at());
    }

    private static boolean onOpenSide(Vec3 point, Plane plane)
    {
        return (get(point, plane.axis()) - plane.at()) * plane.sign() > SHORT;
    }

    private static Vec3 mirror(Vec3 point, Plane plane)
    {
        return with(point, plane.axis(), 2 * plane.at() - get(point, plane.axis()));
    }

    /** @return the glance at a point of a plane, when iron faces open air there and the point keeps clear of any edge where the face ends, or null */
    private static @Nullable Glance glance(Grid grid, Vec3 at, Plane plane)
    {
        int axis = plane.axis();
        int iron = plane.sign() > 0 ? plane.at() - 1 : plane.at();
        int[] block = { (int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z) };
        block[axis] = iron;
        if (!isFace(grid, block, axis, plane.sign()))
            return null;
        for (int other = 0; other < 3; other++)
        {
            if (other == axis)
                continue;
            double fraction = get(at, other) - block[other];
            int side = fraction < EDGE ? -1 : fraction > 1 - EDGE ? 1 : 0;
            if (side == 0)
                continue;
            int[] beside = block.clone();
            beside[other] += side;
            if (!isFace(grid, beside, axis, plane.sign()))
                return null;
        }
        return new Glance(at, axis, plane.sign(), block[0], block[1], block[2]);
    }

    private static boolean isFace(Grid grid, int[] block, int axis, int sign)
    {
        if (grid.at(block[0], block[1], block[2]) != Kind.IRON)
            return false;
        int[] front = block.clone();
        front[axis] += sign;
        return grid.at(front[0], front[1], front[2]) == Kind.OPEN;
    }

    /** @return the planes of every iron face looking into open air near the line between two points */
    private static List<Plane> planes(Grid grid, Vec3 from, List<Vec3> targets, double range)
    {
        // As far off the lines as a bend of a way this long could lie, but no farther than the width of a room or the height of a hall
        double nearest = targets.stream().mapToDouble(from::distanceTo).min().orElse(range);
        double off = Math.sqrt(Math.max(0, range * range - nearest * nearest)) / 2;
        int[] low = new int[3];
        int[] high = new int[3];
        for (int axis = 0; axis < 3; axis++)
        {
            double slack = Math.min(axis == 1 ? AROUND_UP : AROUND, off);
            double min = get(from, axis);
            double max = min;
            for (var to : targets)
            {
                min = Math.min(min, get(to, axis));
                max = Math.max(max, get(to, axis));
            }
            low[axis] = (int) Math.floor(min - slack) - 1;
            high[axis] = (int) Math.floor(max + slack) + 1;
        }
        Set<Plane> planes = new HashSet<>();
        for (int x = low[0]; x <= high[0]; x++)
        {
            for (int y = low[1]; y <= high[1]; y++)
            {
                for (int z = low[2]; z <= high[2]; z++)
                {
                    if (grid.at(x, y, z) != Kind.IRON)
                        continue;
                    int[] block = { x, y, z };
                    for (int axis = 0; axis < 3; axis++)
                    {
                        for (int sign = -1; sign <= 1; sign += 2)
                        {
                            if (isFace(grid, block, axis, sign))
                                planes.add(new Plane(axis, sign > 0 ? block[axis] + 1 : block[axis], sign));
                        }
                    }
                }
            }
        }
        // In a fixed order, so the same blocks give the same way
        var sorted = new ArrayList<>(planes);
        sorted.sort((a, b) -> a.axis() != b.axis() ? Integer.compare(a.axis(), b.axis()) : a.at() != b.at() ? Integer.compare(a.at(), b.at()) : Integer.compare(a.sign(), b.sign()));
        return sorted;
    }

    /** @return whether every block between two points, theirs included, is open, but for a face either lies on */
    public static boolean isClear(Grid grid, Vec3 from, Vec3 to)
    {
        var way = to.subtract(from);
        double length = way.length();
        if (length < SHORT * 2)
            return true;
        var heading = way.scale(1 / length);
        var start = from.add(heading.scale(SHORT));
        return march(grid, start, heading, length - SHORT * 2, block(start)) == null;
    }

    /**
     * Flies a round from a muzzle, glancing off iron as many times as it may, until it meets stone, iron past its last glance, or the end of its range.
     */
    public static Flight fly(Grid grid, Vec3 from, Vec3 heading, int glances, double range)
    {
        var points = new ArrayList<Vec3>();
        var made = new ArrayList<Glance>();
        points.add(from);
        var at = from;
        var way = heading.normalize();
        int[] block = block(from);
        double left = range;
        if (grid.at(block[0], block[1], block[2]) != Kind.OPEN)
            return new Flight(points, made, block, grid.at(block[0], block[1], block[2]));
        while (true)
        {
            var hit = march(grid, at, way, left, block);
            if (hit == null)
            {
                points.add(at.add(way.scale(left)));
                return new Flight(points, made, null, Kind.OPEN);
            }
            var point = with(at.add(way.scale(hit.distance())), hit.axis(), hit.face());
            points.add(point);
            if (hit.kind() != Kind.IRON || made.size() >= glances)
                return new Flight(points, made, hit.block(), hit.kind());
            // It glances, staying in the open block it came through
            int sign = hit.block()[hit.axis()] < hit.before()[hit.axis()] ? 1 : -1;
            made.add(new Glance(point, hit.axis(), sign, hit.block()[0], hit.block()[1], hit.block()[2]));
            way = with(way, hit.axis(), -get(way, hit.axis()));
            left -= hit.distance();
            at = point;
            block = hit.before();
        }
    }

    /** The first block not open along a ray: how far, which block and the open one before it, across which axis it was entered, and that face's coordinate. */
    private record Hit(double distance, int[] block, int[] before, int axis, int face, Kind kind)
    {
    }

    private static int[] block(Vec3 point)
    {
        return new int[] { (int) Math.floor(point.x), (int) Math.floor(point.y), (int) Math.floor(point.z) };
    }

    /** Marches a ray block by block from the open block it starts in, as far as a distance, and returns the first block it enters that is not open. */
    private static @Nullable Hit march(Grid grid, Vec3 from, Vec3 way, double distance, int[] start)
    {
        int[] block = start.clone();
        if (grid.at(block[0], block[1], block[2]) != Kind.OPEN)
            return new Hit(0, block, block, 0, block[0], grid.at(block[0], block[1], block[2]));
        int[] step = new int[3];
        double[] next = new double[3];
        double[] delta = new double[3];
        for (int axis = 0; axis < 3; axis++)
        {
            double heading = get(way, axis);
            double position = get(from, axis);
            if (Math.abs(heading) < 1.0E-9)
            {
                step[axis] = 0;
                next[axis] = Double.POSITIVE_INFINITY;
                delta[axis] = Double.POSITIVE_INFINITY;
                continue;
            }
            step[axis] = heading > 0 ? 1 : -1;
            double boundary = heading > 0 ? block[axis] + 1 : block[axis];
            next[axis] = (boundary - position) / heading;
            delta[axis] = Math.abs(1 / heading);
        }
        while (true)
        {
            int axis = next[0] <= next[1] && next[0] <= next[2] ? 0 : next[1] <= next[2] ? 1 : 2;
            double travelled = Math.max(0, next[axis]);
            if (travelled > distance)
                return null;
            int[] before = block.clone();
            // Through an edge or a corner, it passes only where every block meeting there is open, so the way found and the way flown agree however
            // the last bit of a sum rounds
            for (int other = 0; other < 3; other++)
            {
                if (other == axis || next[other] - next[axis] > TIE)
                    continue;
                int[] beside = before.clone();
                beside[other] += step[other];
                var kind = grid.at(beside[0], beside[1], beside[2]);
                if (kind != Kind.OPEN)
                    return new Hit(travelled, beside, before, other, step[other] > 0 ? beside[other] : beside[other] + 1, kind);
                block[other] += step[other];
                next[other] += delta[other];
            }
            int[] side = before.clone();
            side[axis] += step[axis];
            var sideKind = grid.at(side[0], side[1], side[2]);
            if (sideKind != Kind.OPEN)
                return new Hit(travelled, side, before, axis, step[axis] > 0 ? side[axis] : side[axis] + 1, sideKind);
            block[axis] += step[axis];
            next[axis] += delta[axis];
            var kind = grid.at(block[0], block[1], block[2]);
            if (kind != Kind.OPEN)
                return new Hit(travelled, block.clone(), before, axis, step[axis] > 0 ? block[axis] : block[axis] + 1, kind);
        }
    }

    static double get(Vec3 point, int axis)
    {
        return axis == 0 ? point.x : axis == 1 ? point.y : point.z;
    }

    static Vec3 with(Vec3 point, int axis, double value)
    {
        return axis == 0 ? new Vec3(value, point.y, point.z) : axis == 1 ? new Vec3(point.x, value, point.z) : new Vec3(point.x, point.y, value);
    }
}
