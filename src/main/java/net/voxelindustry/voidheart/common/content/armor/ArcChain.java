package net.voxelindustry.voidheart.common.content.armor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Which mobs an arc conductor's arc runs through: from the one it was thrown at, on to the nearest one not yet struck within a leap of the last, as long as
 * nothing stands between them, until it has struck as many as it can.
 */
public final class ArcChain
{
    /** A mob the arc could strike, where its middle is. */
    public record Point(int id, double x, double y, double z)
    {
        public double distanceSquared(Point other)
        {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private ArcChain()
    {
    }

    /**
     * @param first  the mob the arc was thrown at, struck first
     * @param others the mobs it could leap on to
     * @param clear  whether the arc can leap from one to another, nothing standing between them
     * @return the mobs struck, in the order the arc reaches them
     */
    public static List<Point> run(Point first, List<Point> others, int most, double leap, BiPredicate<Point, Point> clear)
    {
        var struck = new ArrayList<Point>();
        struck.add(first);
        var left = new ArrayList<>(others);
        left.removeIf(point -> point.id() == first.id());
        double reach = leap * leap;
        while (struck.size() < most)
        {
            var last = struck.getLast();
            Point next = null;
            double nearest = reach;
            for (var point : left)
            {
                double distance = last.distanceSquared(point);
                if (distance <= nearest && clear.test(last, point))
                {
                    next = point;
                    nearest = distance;
                }
            }
            if (next == null)
                break;
            struck.add(next);
            left.remove(next);
        }
        return struck;
    }
}
