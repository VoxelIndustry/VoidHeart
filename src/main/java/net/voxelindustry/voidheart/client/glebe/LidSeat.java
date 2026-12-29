package net.voxelindustry.voidheart.client.glebe;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The piece of a ripe cell's harvest a lid lies on, a box turned any way, worked out from its model's own faces so that it is found however the cell's shape
 * was picked and turned. In pixels of the cell's block.
 *
 * @param middle its middle
 * @param axes   the ways its three edges run, square to each other
 * @param size   how long each of those is
 * @param faces  the sides an eye may open on, a bit for each: drawn, and with nothing standing against them
 */
record LidSeat(Vector3f middle, Vector3f[] axes, float[] size, int faces)
{
    /** A side is an axis' twice over, one more for the one facing against it. */
    static final int SIDES = 6;

    /** A piece thinner than this holds no eye. */
    private static final float SMALLEST = 2.5F;
    /** How near two corners are to be one. */
    private static final float SAME     = 0.02F;
    /** How far off a side something has to stand to leave it clear, and how far past its own sides it is taken to reach. */
    private static final float CLEAR    = 0.75F, WIDER = 0.25F;
    /** A side facing down more than this is under its piece. */
    private static final float UNDER    = -0.8F;
    /** One facing up or down no more than this is upright. */
    private static final float UPRIGHT  = 0.7F;

    /**
     * Where an eye lies on a side as its watcher sees it.
     *
     * @param corner its top left
     * @param across the way its rows run, {@code up} its columns and {@code out} the way it faces
     * @param pixels how many it is across and high, 3 or 4
     */
    record Spot(Vector3f corner, Vector3f across, Vector3f up, Vector3f out, int pixels)
    {
        /** One of its corners, from its top left round against the clock, so many pixels off its side. */
        Vector3f corner(int index, float off)
        {
            int right = index >= 2 ? pixels : 0, down = index == 1 || index == 2 ? pixels : 0;
            return new Vector3f(corner).fma(right, across).fma(-down, up).fma(off, out);
        }
    }

    /** The largest piece among some faces, each four corners one after another, or null if none is large enough. */
    static @Nullable LidSeat among(List<Vector3f[]> quads)
    {
        var boxes = boxes(quads);
        LidSeat best = null;
        float most = 0;
        for (var box : boxes)
        {
            float volume = box.size[0] * box.size[1] * box.size[2];
            if (Math.min(box.size[0], Math.min(box.size[1], box.size[2])) >= SMALLEST && volume > most + SAME)
            {
                best = box;
                most = volume;
            }
        }
        if (best == null)
            return null;
        int open = 0;
        for (int side = 0; side < SIDES; side++)
        {
            var before = new Vector3f(best.middle).fma(best.size[side / 2] / 2 + CLEAR, best.out(side));
            boolean blocked = false;
            for (var box : boxes)
                blocked |= box != best && box.holds(before);
            if (!blocked)
                open |= best.faces & 1 << side;
        }
        return new LidSeat(best.middle, best.axes, best.size, open);
    }

    /** A box of its own standing at a point, turned by a yaw in radians, all its sides clear. */
    static LidSeat box(Vector3f middle, float yaw, float size)
    {
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        return new LidSeat(middle, new Vector3f[] { new Vector3f(cos, 0, sin), new Vector3f(0, 1, 0), new Vector3f(-sin, 0, cos) }, new float[] { size, size, size },
                (1 << SIDES) - 1);
    }

    private static List<LidSeat> boxes(List<Vector3f[]> quads)
    {
        var left = new ArrayList<>(quads);
        var boxes = new ArrayList<LidSeat>();
        while (!left.isEmpty())
        {
            var box = new ArrayList<Vector3f[]>();
            box.add(left.removeLast());
            for (int i = 0; i < box.size(); i++)
            {
                var of = box.get(i);
                left.removeIf(other -> shared(of, other) >= 2 && box.add(other));
            }
            var measured = measured(box);
            if (measured != null)
                boxes.add(measured);
        }
        return boxes;
    }

    private static int shared(Vector3f[] one, Vector3f[] other)
    {
        int shared = 0;
        for (var a : one)
            for (var b : other)
                if (a.distanceSquared(b) < SAME * SAME)
                    shared++;
        return shared;
    }

    private static @Nullable LidSeat measured(List<Vector3f[]> quads)
    {
        var first = quads.getFirst();
        var x = new Vector3f(first[1]).sub(first[0]);
        var y = new Vector3f(first[3]).sub(first[0]);
        if (x.length() < SAME || y.length() < SAME)
            return null;
        var axes = new Vector3f[] { x.normalize(), y.normalize(), new Vector3f(x).cross(y).normalize() };
        var size = new float[3];
        var middle = new Vector3f();
        for (int axis = 0; axis < 3; axis++)
        {
            float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
            for (var quad : quads)
                for (var corner : quad)
                {
                    float along = corner.dot(axes[axis]);
                    low = Math.min(low, along);
                    high = Math.max(high, along);
                }
            size[axis] = high - low;
            middle.fma((low + high) / 2, axes[axis]);
        }
        var box = new LidSeat(middle, axes, size, 0);
        int faces = 0;
        for (var quad : quads)
        {
            var at = new Vector3f(quad[0]).add(quad[2]).mul(0.5F).sub(middle);
            for (int side = 0; side < SIDES; side++)
                if (Math.abs(at.dot(box.out(side)) - size[side / 2] / 2) < SAME)
                    faces |= 1 << side;
        }
        return new LidSeat(middle, axes, size, faces);
    }

    private boolean holds(Vector3f point)
    {
        var from = new Vector3f(point).sub(middle);
        for (int axis = 0; axis < 3; axis++)
            if (Math.abs(from.dot(axes[axis])) > size[axis] / 2 + WIDER)
                return false;
        return true;
    }

    /** Which way a side faces. */
    Vector3f out(int side)
    {
        return new Vector3f(axes[side / 2]).mul(side % 2 == 0 ? 1 : -1);
    }

    /** The open side facing most along a way, one kept to unless another faces it clearly more; -1 with none. */
    int facing(Vector3fc way, int kept, float margin)
    {
        int best = -1;
        float most = -Float.MAX_VALUE;
        for (int side = 0; side < SIDES; side++)
        {
            if ((faces & 1 << side) == 0)
                continue;
            float along = out(side).dot(way) + (side == kept ? margin : 0);
            if (along > most)
            {
                most = along;
                best = side;
            }
        }
        return best;
    }

    /** The open side facing most along a way, never the one under it; -1 with none. */
    int outward(Vector3fc way)
    {
        int upright = 0;
        for (int side = 0; side < SIDES; side++)
            if (out(side).y > UNDER)
                upright |= 1 << side;
        return new LidSeat(middle, axes, size, faces & upright).facing(way, -1, 0);
    }

    /** Where an eye lies on a side, upright as someone looking a way sees it. */
    Spot spot(int side, Vector3fc looking)
    {
        var out = out(side);
        // What is up to them: on an upright side, up; on one facing up or down, what of up isn't along where they look
        var above = new Vector3f(0, 1, 0);
        if (Math.abs(out.y) > UPRIGHT)
            above.fma(-looking.y(), looking);
        Vector3f up = null;
        int upright = 0;
        for (int axis = 0; axis < 3; axis++)
        {
            if (axis == side / 2)
                continue;
            float along = axes[axis].dot(above);
            if (up == null || Math.abs(along) > up.dot(above))
            {
                up = new Vector3f(axes[axis]).mul(along < 0 ? -1 : 1);
                upright = axis;
            }
        }
        var across = new Vector3f(up).cross(out);
        float high = size[upright], wide = size[3 - upright - side / 2];
        int pixels = Math.min(high, wide) > 3.5F ? 4 : 3;
        // Whole pixels in from its edges, nearer its foot where it can't be even
        float in = (float) Math.floor((wide - pixels) / 2 + SAME), down = (float) Math.ceil((high - pixels) / 2 - SAME);
        var corner = new Vector3f(middle).fma(size[side / 2] / 2, out).fma(high / 2 - down, up).fma(in - wide / 2, across);
        return new Spot(corner, across, up, out, pixels);
    }
}
