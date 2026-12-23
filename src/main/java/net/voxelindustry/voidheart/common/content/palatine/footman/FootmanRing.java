package net.voxelindustry.voidheart.common.content.palatine.footman;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Where Footmen stand round whom they fight: spread evenly about them, each taking the place nearest the way it came from, so that none crosses another
 * and their foe is soon shut in on every side. Pure and unit tested.
 */
public final class FootmanRing
{
    private FootmanRing()
    {
    }

    /**
     * The bearing each takes, given the bearing each now stands on, both in radians about their foe and in the same order.
     */
    public static double[] places(double[] bearings)
    {
        int many = bearings.length;
        var order = new Integer[many];
        Arrays.setAll(order, n -> n);
        Arrays.sort(order, Comparator.comparingDouble(n -> wrap(bearings[n])));
        double apart = 2 * Math.PI / Math.max(1, many);
        // Turned as a whole to where they have least to go, by the mean of how far each is off its place
        double x = 0, y = 0;
        for (int n = 0; n < many; n++)
        {
            double off = bearings[order[n]] - n * apart;
            x += Math.cos(off);
            y += Math.sin(off);
        }
        double turned = Math.hypot(x, y) < 1.0E-6 ? many == 0 ? 0 : bearings[order[0]] : Math.atan2(y, x);
        var places = new double[many];
        for (int n = 0; n < many; n++)
            places[order[n]] = turned + n * apart;
        return places;
    }

    static double wrap(double angle)
    {
        double turn = angle % (2 * Math.PI);
        return turn < 0 ? turn + 2 * Math.PI : turn;
    }
}
