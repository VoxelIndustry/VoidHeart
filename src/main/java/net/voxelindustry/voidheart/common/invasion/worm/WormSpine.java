package net.voxelindustry.voidheart.common.invasion.worm;

import java.util.ArrayList;
import java.util.List;

/**
 * The way the worm's head has come, newest first, which its body follows like a chain: each segment lies as far back along it as its place in the
 * body, so a body slithering or heaving through the sea only ever lies where its head has been. Past the oldest point the way runs straight on back
 * the way it last came.
 */
public final class WormSpine
{
    private static final double STEP = 0.25;
    /** It keeps a little more way than the body needs. */
    private static final double KEPT = JormungandrBalance.LENGTH + 4;

    private final List<double[]> points = new ArrayList<>();
    private double length;

    /** Lays the whole spine at once, head first, as when the worm comes out already stretched along its way. */
    public void lay(List<double[]> headFirst)
    {
        points.clear();
        length = 0;
        for (var point : headFirst)
        {
            if (!points.isEmpty())
                length += distance(points.getLast(), point);
            points.add(new double[] { point[0], point[1], point[2] });
        }
    }

    /** Lays the spine straight back from the head, against a facing in degrees as Minecraft counts yaw. */
    public void layStraight(double x, double y, double z, float yaw)
    {
        double backX = Math.sin(Math.toRadians(yaw)), backZ = -Math.cos(Math.toRadians(yaw));
        var line = new ArrayList<double[]>();
        for (double back = 0; back <= KEPT; back += 1)
            line.add(new double[] { x + backX * back, y, z + backZ * back });
        lay(line);
    }

    /** Moves the head to a new place. */
    public void advance(double x, double y, double z)
    {
        if (points.isEmpty())
        {
            points.add(new double[] { x, y, z });
            return;
        }
        var head = points.getFirst();
        var to = new double[] { x, y, z };
        if (points.size() > 1 && distance(points.get(1), head) < STEP)
        {
            // The head point is still too near the last one kept, so it slides on rather than leaving a point behind
            length += distance(points.get(1), to) - distance(points.get(1), head);
            head[0] = x;
            head[1] = y;
            head[2] = z;
        }
        else
        {
            points.addFirst(to);
            length += distance(head, to);
        }
        while (points.size() > 2 && length - distance(points.get(points.size() - 2), points.getLast()) > KEPT)
        {
            length -= distance(points.get(points.size() - 2), points.getLast());
            points.removeLast();
        }
    }

    public boolean isEmpty()
    {
        return points.isEmpty();
    }

    /** @return the points kept, head first, for saving */
    public List<double[]> points()
    {
        return points;
    }

    public double length()
    {
        return length;
    }

    /**
     * @param back how far back from the head, along the way it came
     * @return the place that far back and the way the body faces there, toward the head, as {x, y, z, yaw, pitch} in degrees as Minecraft counts them
     */
    public double[] at(double back)
    {
        if (points.isEmpty())
            return new double[] { 0, 0, 0, 0, 0 };
        double dx = 0, dy = 0, dz = 1;
        double left = back;
        for (int i = 1; i < points.size(); i++)
        {
            double[] near = points.get(i - 1), far = points.get(i);
            double piece = distance(near, far);
            if (piece < 1e-9)
                continue;
            dx = (near[0] - far[0]) / piece;
            dy = (near[1] - far[1]) / piece;
            dz = (near[2] - far[2]) / piece;
            if (left <= piece)
                return pose(near[0] - dx * left, near[1] - dy * left, near[2] - dz * left, dx, dy, dz);
            left -= piece;
        }
        double[] last = points.getLast();
        return pose(last[0] - dx * left, last[1] - dy * left, last[2] - dz * left, dx, dy, dz);
    }

    /** @return how far back a segment of the body lies, 0 the first behind the head */
    public static double backOf(int segment)
    {
        return JormungandrBalance.SPACING * (segment + 1);
    }

    private static double[] pose(double x, double y, double z, double dx, double dy, double dz)
    {
        double flat = Math.hypot(dx, dz);
        return new double[] { x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(-Math.atan2(dy, flat)) };
    }

    private static double distance(double[] a, double[] b)
    {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
