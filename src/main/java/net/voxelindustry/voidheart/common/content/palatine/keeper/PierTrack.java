package net.voxelindustry.voidheart.common.content.palatine.keeper;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance.*;

/**
 * The way a Verger goes round a pier without end: winding up it, turning back on itself near the top, winding down between the coils it went up by, and
 * turning again near the foot. Unrolled off the pier it is two slanted lines joined by a half circle at either end, so however long it goes on it never
 * crosses its own body. Pure and unit tested.
 *
 * @param low  the lowest and the highest the middle of its body goes
 */
public record PierTrack(double x, double z, double low, double high)
{
    /** How far apart two coils lie, middle to middle. */
    static final double APART = 5.5;
    private static final double SIN = APART / (Math.PI * COIL);
    private static final double COS = Math.sqrt(1 - SIN * SIN);
    private static final double CAP = Math.PI * APART / 2;

    private double strand()
    {
        return Math.max(1, (high - low - APART) / SIN);
    }

    public double length()
    {
        return 2 * strand() + 2 * CAP;
    }

    /** Where the way goes at a length along it, any length being taken round it as often as it goes: {x, y, z}. */
    public double[] at(double along)
    {
        double strand = strand(), s = along % length();
        if (s < 0)
            s += length();
        // On the unrolled pier: a along its girth and h up it, from the foot's half circle
        double middleA, middleH, turn, a, h;
        double half = APART / 2;
        if (s < strand)
        {
            a = s * COS + SIN * half;
            h = low + half + s * SIN - COS * half;
        }
        else if (s < strand + CAP)
        {
            middleA = strand * COS;
            middleH = low + half + strand * SIN;
            turn = (s - strand) / half;
            a = middleA + half * (SIN * Math.cos(turn) + COS * Math.sin(turn));
            h = middleH + half * (-COS * Math.cos(turn) + SIN * Math.sin(turn));
        }
        else if (s < 2 * strand + CAP)
        {
            double back = 2 * strand + CAP - s;
            a = back * COS - SIN * half;
            h = low + half + back * SIN + COS * half;
        }
        else
        {
            turn = (s - 2 * strand - CAP) / half;
            a = half * (-SIN * Math.cos(turn) - COS * Math.sin(turn));
            h = low + half + half * (COS * Math.cos(turn) - SIN * Math.sin(turn));
        }
        double angle = a / COIL;
        return new double[] { x + Math.cos(angle) * COIL, h, z + Math.sin(angle) * COIL };
    }

    /** The way it heads at a length along it, one block long. */
    public double[] heading(double along)
    {
        return between(at(along - 0.05), at(along + 0.05));
    }

    static double[] between(double[] from, double[] to)
    {
        double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        double length = Math.max(1e-9, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return new double[] { dx / length, dy / length, dz / length };
    }
}
