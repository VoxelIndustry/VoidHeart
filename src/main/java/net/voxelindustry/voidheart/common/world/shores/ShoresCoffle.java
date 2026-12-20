package net.voxelindustry.voidheart.common.world.shores;

import java.util.ArrayList;
import java.util.SplittableRandom;

/**
 * How a coffle walks a drove road: a line of a moored world's people roped wrist to wrist, a herald at its head and Taken driving it, out of the
 * mooring's tower door, along the road to the muster's, across it and up it through the gatehouse until its last captive is in. Its head steps on only
 * while every one of it keeps up, as a wave's column does ({@link ShoresMarch}). Pure, so it can be tested without a world.
 */
public final class ShoresCoffle
{
    /** How many captives a coffle leads, short of what its world has left or its muster's pens have room for. */
    public static final int    CAPTIVES_LEAST = 3, CAPTIVES_MOST = 6;
    /** How many Taken drive it, besides its herald. */
    public static final int    ESCORT_LEAST   = 2, ESCORT_MOST = 4;
    /** How far behind the herald its first captive walks, how far apart its captives walk and how far behind the last its rear driver. */
    public static final double LEAD = 3, GAP = 2, REAR = 2;
    /** How far to either side of the road's middle its flanking drivers walk, on its track. */
    public static final double FLANK = 1.2;
    /** How far its head steps each tick it may: a shuffle, slower than a wave's march. */
    public static final double STEP = 0.07;
    /** How often a muster sends one while somebody is in its dominion, give or take {@link #EVERY_JITTER}. */
    public static final int    EVERY = 4 * 60 * 20, EVERY_JITTER = 60 * 20;
    /** How far either way of a place the heading is taken, so a member's side turns smoothly round a bend. */
    private static final double HEADING_SPAN = 1.5;

    private ShoresCoffle()
    {
    }

    /** How many captives a coffle leads, drawn between the least and the most, but no more than its world has left nor its muster's pens can take. */
    public static int captives(SplittableRandom random, int peopleLeft, int penRoom)
    {
        int drawn = CAPTIVES_LEAST + random.nextInt(CAPTIVES_MOST - CAPTIVES_LEAST + 1);
        return Math.max(0, Math.min(drawn, Math.min(peopleLeft, penRoom)));
    }

    /** How many Taken drive a coffle of so many captives, besides its herald. */
    public static int escort(int captives)
    {
        return Math.clamp(1 + captives / 2, ESCORT_LEAST, ESCORT_MOST);
    }

    /** How long a coffle stretches from its herald to its rear driver. */
    public static double length(int captives)
    {
        return LEAD + Math.max(0, captives - 1) * GAP + REAR;
    }

    /** How far behind the head a captive by its place in the line walks. */
    public static double captiveBehind(int captive)
    {
        return LEAD + captive * GAP;
    }

    /**
     * How far behind the head a driver walks and to which side, -1, 0 or 1 by {@link #FLANK}: the first ones flank the line, alternating sides, and the
     * last walks behind it.
     */
    public static double[] driver(int driver, int drivers, int captives)
    {
        if (driver == drivers - 1)
            return new double[] { length(captives), 0 };
        double behind = LEAD + (driver + 0.5) * Math.max(1, captives - 1) * GAP / Math.max(1, drivers - 1);
        return new double[] { behind, driver % 2 == 0 ? -1 : 1 };
    }

    /**
     * Where one of a coffle walks with its head a distance along its way: so far behind the head and to one side by {@link #FLANK}, or on the way's middle
     * where the ground to that side isn't level with it, as where two roads run side by side at different heights. Returns x, feet y and z.
     */
    public static double[] place(ShoresPlan plan, Route route, double head, double behind, double side)
    {
        var middle = route.at(head - behind);
        if (side == 0)
            return middle;
        var flank = route.at(head - behind, side * FLANK);
        int ground = ShoresTerrain.surface(plan, (int) Math.floor(flank[0]), (int) Math.floor(flank[2]));
        return Math.abs(ground - (flank[1] - 1)) <= 1 ? flank : middle;
    }

    /** How long a coffle rests before it is next sent. */
    public static int rest(SplittableRandom random)
    {
        return EVERY - EVERY_JITTER + random.nextInt(2 * EVERY_JITTER + 1);
    }

    /** The head's next place along the road: a step on toward its end, or where it is while one of it lags more than {@link ShoresMarch#STRAGGLE}. */
    public static double advance(double head, double end, double lag)
    {
        if (lag > ShoresMarch.STRAGGLE)
            return head;
        return Math.min(end, head + STEP);
    }

    /**
     * The way a coffle walks from a drove road's start: the road's middle a block at a time, then across the muster's road at the depth it meets it and up
     * its middle through the gatehouse, far enough inside that a coffle as long as any stands wholly in when its head stops. Places are the middles of
     * blocks at the feet's height.
     */
    public static Route route(ShoresMuster muster, ShoresDroves.Drove drove)
    {
        var points = new ArrayList<double[]>();
        for (int[] step : drove.walk())
            points.add(new double[] { step[0] + 0.5, step[1], step[2] + 0.5 });
        int[] last = drove.walk().getLast();
        int axis = muster.axis();
        int join = drove.join();
        for (int u = ShoresDroves.JOIN_U - 1; u >= 0; u--)
            points.add(new double[] { axis + drove.side() * u + 0.5, muster.floorAt(join), last[2] + 0.5 });
        int end = Math.min(ShoresMarch.formingHead(muster), ShoresMuster.CAMP_START + ShoresMarch.IN_GATE + (int) Math.ceil(length(CAPTIVES_MOST)));
        for (int inland = join + 1; inland <= end; inland++)
            points.add(new double[] { axis + 0.5, muster.floorAt(inland), -inland + 0.5 });
        return new Route(points);
    }

    /** A way walked, a place at a time, measured along its length. */
    public static final class Route
    {
        private final double[][] points;
        private final double[]   along;

        Route(java.util.List<double[]> points)
        {
            this.points = points.toArray(double[][]::new);
            along = new double[this.points.length];
            for (int i = 1; i < this.points.length; i++)
                along[i] = along[i - 1] + Math.hypot(this.points[i][0] - this.points[i - 1][0], this.points[i][2] - this.points[i - 1][2]);
        }

        public double length()
        {
            return along[along.length - 1];
        }

        public int size()
        {
            return points.length;
        }

        public double[] point(int index)
        {
            return points[index].clone();
        }

        /** The place a distance along, at the middle of the way: x, feet y and z, the feet those of the nearer of the two places it lies between. */
        public double[] at(double distance)
        {
            double s = Math.clamp(distance, 0, length());
            int index = segment(s);
            if (index >= points.length - 1)
                return points[points.length - 1].clone();
            double span = along[index + 1] - along[index];
            double t = span <= 0 ? 0 : (s - along[index]) / span;
            var from = points[index];
            var to = points[index + 1];
            return new double[] { from[0] + (to[0] - from[0]) * t, t < 0.5 ? from[1] : to[1], from[2] + (to[2] - from[2]) * t };
        }

        /** The place a distance along and to one side of the way's middle, a positive side to its right walking on. */
        public double[] at(double distance, double side)
        {
            var place = at(distance);
            if (side == 0)
                return place;
            var back = at(distance - HEADING_SPAN);
            var on = at(distance + HEADING_SPAN);
            double dx = on[0] - back[0];
            double dz = on[2] - back[2];
            double norm = Math.hypot(dx, dz);
            if (norm < 1e-6)
                return place;
            // Right of a heading (dx, dz) in Minecraft's frame, x east and z south
            place[0] += -dz / norm * side;
            place[2] += dx / norm * side;
            return place;
        }

        private int segment(double s)
        {
            int low = 0;
            int high = along.length - 1;
            while (low < high)
            {
                int mid = (low + high + 1) >>> 1;
                if (along[mid] <= s)
                    low = mid;
                else
                    high = mid - 1;
            }
            return low;
        }
    }
}
