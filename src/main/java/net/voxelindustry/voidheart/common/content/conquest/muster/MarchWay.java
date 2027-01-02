package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Finds the way a column takes from one mark to the next: the shortest over the ground that keeps to where two can walk abreast if it can, drawn straight
 * wherever nothing stands across, its corners rounded, as points half a block apart. Pure and unit tested.
 */
public final class MarchWay
{
    /** How far apart the points of a way are. */
    public static final double STEP = 0.5;
    /** How far either side of a way's middle its two files walk. */
    public static final double FILE = 1;

    /** @param wide whether two can walk abreast there */
    public record Point(Vec3 at, boolean wide)
    {
    }

    /** @param whole whether it comes to where it was to lead, or only as near as it can */
    public record Way(List<Point> points, boolean whole)
    {
    }

    /** What keeping to a narrow place, and climbing or dropping a block, cost beside walking one. */
    private static final double NARROW = 3, HEIGHT = 0.4;
    /** How far a way may stray from the straight one, and how many places are looked at before it is given up. */
    private static final double STRAYS = 1.7, STRAYS_AT_LEAST = 14;
    private static final int    MOST   = 2600;
    private static final double THERE  = 0.8, LEVEL = 1.3;

    private static final int[][] SIDES = { { 1, 0 }, { 0, 1 }, { -1, 0 }, { 0, -1 }, { 1, 1 }, { -1, 1 }, { -1, -1 }, { 1, -1 } };

    private final Ground            ground;
    private final double            middle;
    private final Vec3              to;
    private final Map<Long, Double> known = new HashMap<>();

    private record Node(int x, int z, double y, @Nullable Node before, double walked, double cost)
    {
        private long key()
        {
            return BlockPos.asLong(x, Mth.floor(y + 1e-4), z);
        }
    }

    private MarchWay(Ground ground, double width, Vec3 to)
    {
        this.ground = ground;
        this.to = to;
        // Somebody more than a block wide walks along the lines between blocks
        middle = Mth.floor(width + 1) % 2 == 1 ? 0.5 : 0;
    }

    public static Way find(Ground ground, double width, Vec3 from, Vec3 to)
    {
        return new MarchWay(ground, width, to).find(from);
    }

    private double stand(int x, int z, double from)
    {
        long key = BlockPos.asLong(x, (int) Math.round(from * 8) & 0x7FF, z);
        return known.computeIfAbsent(key, unknown -> ground.stand(x + middle, z + middle, from));
    }

    private boolean wide(int x, int z, double y)
    {
        for (int side = 0; side < 4; side++)
            if (Double.isNaN(stand(x + SIDES[side][0], z + SIDES[side][1], y)))
                return false;
        return true;
    }

    private double far(int x, int z)
    {
        double dx = Math.abs(x + middle - to.x), dz = Math.abs(z + middle - to.z);
        return Math.max(dx, dz) + (Math.sqrt(2) - 1) * Math.min(dx, dz);
    }

    private Way find(Vec3 from)
    {
        double strays = Math.max(STRAYS_AT_LEAST, from.distanceTo(to) * STRAYS);
        var open = new PriorityQueue<Node>((one, other) -> Double.compare(one.cost, other.cost));
        var best = new HashMap<Long, Double>();
        var done = new HashSet<Long>();
        var first = first(from);
        if (first == null)
            return new Way(List.of(), false);
        open.add(first);
        best.put(first.key(), 0D);
        var nearest = first;
        while (!open.isEmpty() && done.size() < MOST)
        {
            var node = open.poll();
            if (!done.add(node.key()))
                continue;
            double left = Math.hypot(node.x + middle - to.x, node.z + middle - to.z);
            if (left < THERE && Math.abs(node.y - to.y) < LEVEL)
                return new Way(points(from, node, true), true);
            if (far(node.x, node.z) + Math.abs(node.y - to.y) < far(nearest.x, nearest.z) + Math.abs(nearest.y - to.y))
                nearest = node;
            for (var side : SIDES)
            {
                int x = node.x + side[0], z = node.z + side[1];
                double y = stand(x, z, node.y);
                boolean cut = side[0] != 0 && side[1] != 0 && (Double.isNaN(stand(node.x, z, node.y)) || Double.isNaN(stand(x, node.z, node.y)));
                if (Double.isNaN(y) || cut || Math.hypot(x + middle - from.x, z + middle - from.z) + Math.hypot(x + middle - to.x, z + middle - to.z) > strays)
                    continue;
                double walked = node.walked + Math.hypot(side[0], side[1]) + Math.abs(y - node.y) * HEIGHT + (wide(x, z, y) ? 0 : NARROW);
                var next = new Node(x, z, y, node, walked, walked + far(x, z));
                if (done.contains(next.key()) || best.getOrDefault(next.key(), Double.MAX_VALUE) <= walked)
                    continue;
                best.put(next.key(), walked);
                open.add(next);
            }
        }
        return new Way(points(from, nearest, false), false);
    }

    private @Nullable Node first(Vec3 from)
    {
        int x = (int) Math.round(from.x - middle), z = (int) Math.round(from.z - middle);
        Node nearest = null;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
            {
                double y = stand(x + dx, z + dz, from.y), far = Math.hypot(x + dx + middle - from.x, z + dz + middle - from.z);
                if (!Double.isNaN(y) && (nearest == null || far < nearest.cost))
                    nearest = new Node(x + dx, z + dz, y, null, 0, far);
            }
        return nearest;
    }

    // Drawn straight and round ----------------------------------------------------------------------------------------

    private List<Point> points(Vec3 from, Node last, boolean whole)
    {
        var corners = new ArrayDeque<Point>();
        for (var node = last; node != null; node = node.before)
            corners.addFirst(new Point(new Vec3(node.x + middle, node.y, node.z + middle), wide(node.x, node.z, node.y)));
        var walked = new ArrayList<Point>();
        walked.add(new Point(from, true));
        walked.addAll(corners);
        if (whole)
            walked.add(new Point(to, true));
        return rounded(stepped(straight(walked)));
    }

    /** Leaves out every corner that can be walked past in a straight line. */
    private List<Vec3> straight(List<Point> walked)
    {
        var kept = new ArrayList<Vec3>();
        kept.add(walked.getFirst().at());
        for (int at = 0; at < walked.size() - 1; )
        {
            int next = at + 1;
            boolean narrow = !walked.get(next).wide();
            for (int past = at + 2; past < walked.size(); past++)
            {
                narrow |= !walked.get(past).wide();
                if (!clear(walked.get(at).at(), walked.get(past).at(), narrow))
                    break;
                next = past;
            }
            kept.add(walked.get(next).at());
            at = next;
        }
        return kept;
    }

    private boolean clear(Vec3 from, Vec3 to, boolean narrow)
    {
        double length = to.subtract(from).horizontalDistance(), y = from.y;
        int steps = Math.max(1, Mth.ceil(length / STEP));
        for (int step = 1; step <= steps; step++)
        {
            double share = step / (double) steps, x = Mth.lerp(share, from.x, to.x), z = Mth.lerp(share, from.z, to.z);
            y = ground.stand(x, z, y);
            if (Double.isNaN(y) || !narrow && !abreast(new Vec3(x, y, z), to.subtract(from)))
                return false;
        }
        return Math.abs(y - to.y) < 0.6;
    }

    /** Whether a body has room on either side of a point, for a way going through it. */
    private boolean abreast(Vec3 at, Vec3 way)
    {
        double length = way.horizontalDistance();
        if (length < 1e-6)
            return true;
        double x = -way.z / length * FILE, z = way.x / length * FILE;
        return ground.stands(at.x + x, at.z + z, at.y) && ground.stands(at.x - x, at.z - z, at.y);
    }

    private List<Vec3> stepped(List<Vec3> corners)
    {
        var points = new ArrayList<Vec3>();
        points.add(corners.getFirst());
        double over = 0;
        for (int corner = 1; corner < corners.size(); corner++)
        {
            var from = corners.get(corner - 1);
            var to = corners.get(corner);
            double length = to.subtract(from).horizontalDistance();
            for (double along = STEP - over; along <= length; along += STEP)
            {
                double x = Mth.lerp(along / length, from.x, to.x), z = Mth.lerp(along / length, from.z, to.z), before = points.getLast().y;
                double y = ground.stand(x, z, before);
                points.add(new Vec3(x, Double.isNaN(y) ? before : y, z));
            }
            over = (over + length) % STEP;
        }
        return points;
    }

    private List<Point> rounded(List<Vec3> points)
    {
        var rounded = new ArrayList<Point>();
        for (int i = 0; i < points.size(); i++)
        {
            var at = points.get(i);
            int reach = Math.min(3, Math.min(i, points.size() - 1 - i));
            var sum = Vec3.ZERO;
            for (int near = i - reach; near <= i + reach; near++)
                sum = sum.add(points.get(near));
            sum = sum.scale(1.0 / (reach * 2 + 1));
            var way = points.get(Math.min(points.size() - 1, i + 1)).subtract(points.get(Math.max(0, i - 1)));
            boolean wide = abreast(at, way);
            double y = ground.stand(sum.x, sum.z, at.y);
            var cut = new Vec3(sum.x, y, sum.z);
            if (Math.abs(y - at.y) < 0.6 && (!wide || abreast(cut, way)))
                at = cut;
            rounded.add(new Point(at, abreast(at, way)));
        }
        return rounded;
    }
}
