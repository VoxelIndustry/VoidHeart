package net.voxelindustry.voidheart.common.content.underway.convoy;

import java.util.ArrayList;
import java.util.List;

/**
 * The way the convoy's head has come, newest first, which its cars follow like links of a chain: a car lies as far back along it as its place in the
 * body. Past the oldest point the way runs straight on back the way it last came.
 */
public final class ConvoyTrail
{
    private static final double STEP = 0.25;
    /** It keeps a little more way than its body needs. */
    private static final double KEPT = ConvoyBalance.BODY_LENGTH + 4;

    private final List<double[]> points = new ArrayList<>();
    private double length;

    /** Lays the trail at once, head first, as when the convoy forms already lying along its tunnel. */
    public void lay(List<double[]> headFirst)
    {
        points.clear();
        length = 0;
        for (var point : headFirst)
        {
            if (!points.isEmpty())
                length += distance(points.getLast(), point);
            points.add(new double[] { point[0], point[1] });
        }
    }

    /** Moves the head to a new place. */
    public void advance(double x, double z)
    {
        if (points.isEmpty())
        {
            points.add(new double[] { x, z });
            return;
        }
        var head = points.getFirst();
        var to = new double[] { x, z };
        if (points.size() > 1 && distance(points.get(1), head) < STEP)
        {
            // The head point is still too near the last one kept, so it slides on rather than leaving a point behind
            length += distance(points.get(1), to) - distance(points.get(1), head);
            head[0] = x;
            head[1] = z;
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

    /**
     * @param back how far back from the head, along the way it came
     * @param yaw  the head's facing in degrees, as Minecraft counts it, for when the trail holds only the head
     * @return the place that far back, as {x, z, the facing there in degrees}
     */
    public double[] at(double back, float yaw)
    {
        double facingX = -Math.sin(Math.toRadians(yaw)), facingZ = Math.cos(Math.toRadians(yaw));
        if (points.isEmpty())
            return new double[] { 0, 0, yaw };
        double left = back;
        for (int i = 1; i < points.size(); i++)
        {
            double[] near = points.get(i - 1), far = points.get(i);
            double piece = distance(near, far);
            if (piece < 1e-9)
                continue;
            facingX = (near[0] - far[0]) / piece;
            facingZ = (near[1] - far[1]) / piece;
            if (left <= piece)
                return new double[] { near[0] - facingX * left, near[1] - facingZ * left, yawOf(facingX, facingZ) };
            left -= piece;
        }
        double[] last = points.getLast();
        return new double[] { last[0] - facingX * left, last[1] - facingZ * left, yawOf(facingX, facingZ) };
    }

    private static double yawOf(double facingX, double facingZ)
    {
        return Math.toDegrees(Math.atan2(-facingX, facingZ));
    }

    private static double distance(double[] a, double[] b)
    {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }
}
