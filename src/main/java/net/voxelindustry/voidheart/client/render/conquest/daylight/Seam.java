package net.voxelindustry.voidheart.client.render.conquest.daylight;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Runs of pixels lit one after another as Firstlight is set, in sixteenths of a block from a corner or the middle of what they are on. */
public final class Seam
{
    static final float OVER = 0.08F;

    /** Round the step a drum's stones lie on, from the middle of its plinth. */
    public static final Seam DRUM  = crease(-22, -21, 22, 21, 6);
    public static final Seam PERCH = crease(-6, -6, 6, 6, 3);

    private static final int   BLOCK = 16;
    private static final int   SOCKET = 5;
    /** How far out of a core's face its seam lies, over the vein laid on it. */
    private static final float ON_CORE = 0.12F;
    /** The grooves over and under the inlay round a table's side, from its foot. */
    private static final int   GROOVE = 4, UNDER = 1;

    /**
     * @param along to the next pixel, {@code across} to its other side, both a pixel long
     * @param spill whether it is only where light falls, from its near side across
     */
    public record Run(Vector3f from, Vector3f along, Vector3f across, int pixels, int first, boolean spill)
    {
    }

    private final List<Run>     runs  = new ArrayList<>();
    private final List<Integer> steps = new ArrayList<>();
    private int length;

    private Seam()
    {
    }

    public List<Run> runs()
    {
        return runs;
    }

    public int length()
    {
        return length;
    }

    public float lit(Betterment betterment, float held)
    {
        float lit = 0;
        for (int step = 1; step <= steps.size(); step++)
        {
            int from = betterment.upTo(step - 1), to = betterment.upTo(step), before = step == 1 ? 0 : steps.get(step - 2);
            lit += (steps.get(step - 1) - before) * Math.clamp((held - from) / (to - from), 0, 1);
        }
        return lit;
    }

    private void run(float x, float y, float z, Vector3f along, Vector3f across, int pixels, int first)
    {
        runs.add(new Run(new Vector3f(x, y, z), along, across, pixels, first, false));
        length = Math.max(length, first + pixels);
    }

    private Seam step()
    {
        steps.add(length);
        return this;
    }

    /** Light from under a box that stands on something wider, in its sides' lowest pixel, falling on what it stands on. */
    static Seam crease(int x0, int z0, int x1, int z1, int y)
    {
        var seam = new Seam();
        int wide = x1 - x0, deep = z1 - z0;
        seam.creased(x0, z0, y, 1, 0, wide);
        seam.creased(x1, z0, y, 0, 1, deep);
        seam.creased(x1, z1, y, -1, 0, wide);
        seam.creased(x0, z1, y, 0, -1, deep);
        return seam.step();
    }

    private void creased(int x, int z, int y, int alongX, int alongZ, int pixels)
    {
        // Clockwise from above, out is to the left
        int outX = alongZ, outZ = -alongX, first = length;
        run(x + outX * OVER, y, z + outZ * OVER, new Vector3f(alongX, 0, alongZ), new Vector3f(0, 1, 0), pixels, first);
        runs.add(new Run(new Vector3f(x, y + OVER, z), new Vector3f(alongX, 0, alongZ), new Vector3f(outX, 0, outZ), pixels, first, true));
    }

    /** Round the sockets of a Conquest Core set facing some way, all lit together, from the middle of its block. */
    public static Seam core(Direction inward)
    {
        var seam = new Seam();
        for (var side : Direction.values())
            if (side.getAxis() != inward.getAxis())
                seam.socket(side, inward);
        return seam.step();
    }

    private void socket(Direction side, Direction up)
    {
        var out = side.step();
        var high = up.step();
        var right = new Vector3f(high).cross(out);
        int reach = SOCKET + 1, pixels = 2 * SOCKET + 1, first = 0;
        for (int edge = 0; edge < 4; edge++)
        {
            var along = edge == 0 ? right : edge == 1 ? new Vector3f(high).negate() : edge == 2 ? new Vector3f(right).negate() : high;
            var across = edge == 0 ? new Vector3f(high).negate() : edge == 1 ? new Vector3f(right).negate() : edge == 2 ? high : right;
            var from = new Vector3f(out).mul(BLOCK / 2F + ON_CORE).fma(-reach, along).fma(-reach, across);
            run(from.x, from.y, from.z, along, across, pixels, first);
            first += pixels;
        }
    }

    /** In one groove round a table, then in the other, from the corner of its footprint at its foot. */
    public static Seam table(OculusFootprint footprint)
    {
        var seam = new Seam();
        var edges = outline(footprint);
        for (int height : new int[] { GROOVE, UNDER })
        {
            for (var at : edges)
                seam.run(at.x * BLOCK + at.way.getStepZ() * OVER, height, at.z * BLOCK - at.way.getStepX() * OVER, new Vector3f(at.way.getStepX(), 0, at.way.getStepZ()),
                        new Vector3f(0, 1, 0), BLOCK, seam.length);
            seam.step();
        }
        return seam;
    }

    /** One side of a table's cell with nothing beside it, from a corner some way, clockwise from above so that the cell lies to its right. */
    record Edge(int x, int z, Direction way)
    {
        private int cellX()
        {
            return x - (way == Direction.SOUTH || way == Direction.WEST ? 1 : 0);
        }

        private int cellZ()
        {
            return z - (way == Direction.WEST || way == Direction.NORTH ? 1 : 0);
        }

        boolean on(OculusFootprint footprint)
        {
            var out = way.getCounterClockWise();
            return has(footprint, cellX(), cellZ()) && !has(footprint, cellX() + out.getStepX(), cellZ() + out.getStepZ());
        }

        private Edge next(OculusFootprint footprint)
        {
            int toX = x + way.getStepX(), toZ = z + way.getStepZ();
            for (var turned : new Direction[] { way.getClockWise(), way, way.getCounterClockWise() })
            {
                var next = new Edge(toX, toZ, turned);
                if (next.on(footprint))
                    return next;
            }
            throw new IllegalStateException("An outline that stops");
        }

        private static boolean has(OculusFootprint footprint, int x, int z)
        {
            return footprint.contains(footprint.minX() + x, footprint.minZ() + z);
        }
    }

    /** Every open side of a table, each followed by the one it runs on into, holes after the outside. */
    static List<Edge> outline(OculusFootprint footprint)
    {
        Set<Edge> walked = new HashSet<>();
        List<Edge> edges = new ArrayList<>();
        for (int z = 0; z <= footprint.depth(); z++)
            for (int x = 0; x <= footprint.width(); x++)
                for (var way : Direction.Plane.HORIZONTAL)
                    for (var at = new Edge(x, z, way); at.on(footprint) && walked.add(at); at = at.next(footprint))
                        edges.add(at);
        return edges;
    }
}
