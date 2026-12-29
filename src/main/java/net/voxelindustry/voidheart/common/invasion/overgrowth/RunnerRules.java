package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.random.RandomGenerator;

/** When a Monstrance at Eden throws its runners, how many daughters it keeps, how far off and how far round from one another, and what a runner bears. Pure. */
public final class RunnerRules
{
    /** How long after it comes to Eden the first goes, and how long until the next once one has or one was cut down, in ticks of its ground. */
    static final int    FIRST = 12000, EVERY = 36000;
    /** How far out one goes, in blocks, how far round from any other, in degrees, and how many ways round are tried. */
    static final int    NEAREST = 192, FURTHEST = 240, APART = 60;
    private static final int WAYS = 24;
    /** How far one grows in a tick, in blocks. */
    public static final float PACE = 0.5F / 20;
    /** How much its tip takes. */
    static final float  HEALTH = 20;
    /** How many daughters it keeps at Eden, how many kinds past that make one more, and how many at most. */
    private static final int KEEPS = 2, KINDS_EACH = 3, MOST = 4;

    /** By how much each hop withers after the next one out, how long one takes over browning and when it is gone, in ticks. */
    static final int    HOP_AFTER = 5, BROWNS = 20, GONE = 32;

    private RunnerRules()
    {
    }

    /** How many daughters and runners it keeps with so many kinds taken. */
    static int keeps(int kinds)
    {
        return kinds < OvergrowthStage.EDEN.kinds ? 0 : Math.min(MOST, KEEPS + (kinds - OvergrowthStage.EDEN.kinds) / KINDS_EACH);
    }

    /**
     * Where to look for ground for the next: the first way round from a rolled start far enough from every other.
     *
     * @param others the offsets of those it has, {dx, dz}
     * @return the offset, or null with no such way left
     */
    static int @Nullable [] site(RandomGenerator random, List<int[]> others)
    {
        double start = random.nextDouble() * Math.PI * 2, distance = NEAREST + 1 + random.nextInt(FURTHEST - NEAREST);
        for (int way = 0; way < WAYS; way++)
        {
            double angle = start + way * Math.PI * 2 / WAYS;
            int[] site = { (int) Math.round(Math.cos(angle) * distance), (int) Math.round(Math.sin(angle) * distance) };
            if (others.stream().allMatch(other -> apart(site, other) >= APART))
                return site;
        }
        return null;
    }

    /** How far round from one another two are, in degrees. */
    static double apart(int[] one, int[] other)
    {
        return Math.abs(Math.toDegrees(Math.IEEEremainder(Math.atan2(one[1], one[0]) - Math.atan2(other[1], other[0]), Math.PI * 2)));
    }

    /** Whether the next carries the garden's third strain rather than its second: whichever fewer of its others do. */
    static boolean third(int seconds, int thirds)
    {
        return thirds < seconds;
    }

    /** How far a hop has dried, from 0 to 1, so long after its turn came, in ticks. */
    public static float dried(float since)
    {
        return Math.clamp(since / BROWNS, 0, 1);
    }

    /** How much of a dried hop still hangs together, from 1 to 0. */
    public static float holds(float since)
    {
        return 1 - Mth.clamp((since - BROWNS) / (GONE - BROWNS), 0, 1);
    }
}
