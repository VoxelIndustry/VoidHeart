package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;

import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * How the cell cases of a magazine cook off, apart from any world. A case set off from cold heats through every stage of its tell; one a burst reaches starts as far along as it lies from that burst, so
 * a chain runs along a rack about a case every half second. A burst hurts what stands in its reach, most at its middle.
 */
public final class CookOff
{
    private CookOff()
    {
    }

    /** @return the ticks a case at a stage of its tell has left before it goes up */
    public static int fuse(int stage)
    {
        return (UnderwayBalance.COOK_STAGES + 1 - stage) * UnderwayBalance.COOK_STAGE_TICKS;
    }

    /** @return the stage a case that far from a burst starts at, one stage less for every block it lies away */
    public static int chainStage(double distance)
    {
        int away = Math.max(1, (int) Math.ceil(distance - 1.0E-9));
        return Math.clamp(UnderwayBalance.COOK_STAGES + 1 - away, 1, UnderwayBalance.COOK_STAGES);
    }

    /** @return what a burst does to what stands that far from it, or nothing beyond its reach */
    public static float damage(double distance)
    {
        if (distance > UnderwayBalance.COOK_REACH)
            return 0;
        return (float) (UnderwayBalance.COOK_DAMAGE * (1 - 0.5 * distance / UnderwayBalance.COOK_REACH));
    }

    /** @return the light a case gives at a stage of its tell, brighter as it heats */
    public static int light(int stage)
    {
        return stage <= 0 ? 0 : 3 + 3 * stage;
    }

    /**
     * Follows a chain through cases at given blocks, by the rule the cases themselves keep: the first is set off from cold, and each burst sets off every case in its reach not yet cooking. It
     * leaves out whether anything solid stands between, which the world decides.
     *
     * @return the tick each case goes up at, counted from when the first was set off, or -1 for a case the chain never reaches
     */
    public static int[] chain(List<int[]> cases, int first)
    {
        int[] bursts = new int[cases.size()];
        Arrays.fill(bursts, -1);
        // Bursts due on the same tick go in the order they were set, as scheduled block ticks do
        var due = new PriorityQueue<long[]>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        long order = 0;
        bursts[first] = fuse(1);
        due.add(new long[] { bursts[first], order++, first });
        while (!due.isEmpty())
        {
            var burst = due.poll();
            int[] at = cases.get((int) burst[2]);
            for (int other = 0; other < cases.size(); other++)
            {
                if (bursts[other] >= 0)
                    continue;
                int[] there = cases.get(other);
                double distance = Math.sqrt(square(there[0] - at[0]) + square(there[1] - at[1]) + square(there[2] - at[2]));
                if (distance > UnderwayBalance.COOK_REACH)
                    continue;
                bursts[other] = (int) burst[0] + fuse(chainStage(distance));
                due.add(new long[] { bursts[other], order++, other });
            }
        }
        return bursts;
    }

    private static double square(int value)
    {
        return (double) value * value;
    }
}
