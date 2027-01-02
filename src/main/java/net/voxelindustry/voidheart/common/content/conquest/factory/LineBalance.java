package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.voxelindustry.voidheart.common.content.abomination.FrameSize;

/** What a soldier costs to make on a line: about four times the essence the organ draws for a body, and none of its maker's blood, corruption or places. */
public final class LineBalance
{
    public static final int TANK  = 4_000;
    public static final int STACK = 64;
    /** How many beats' draw the kiln keeps, so that a field that wavers doesn't stop it. */
    public static final int KEPT_BEATS = 2;

    private LineBalance()
    {
    }

    /** Essence for the whole of a station's work, for the Grafting Arms on each part. */
    public static int essence(Station station, FrameSize size)
    {
        return switch (station)
        {
            case DRUM, ARMOURY -> 0;
            case PRESS -> bySize(size, 400, 900, 1_600);
            case VAT -> bySize(size, 300, 600, 1_100);
            case ARMS -> bySize(size, 150, 250, 350);
            case KILN -> bySize(size, 350, 750, 1_200);
        };
    }

    public static int bulk(FrameSize size)
    {
        return bySize(size, 4, 8, 16);
    }

    public static int flesh(FrameSize size)
    {
        return bySize(size, 2, 4, 8);
    }

    /** Void energy the kiln draws each tick. */
    public static int energy(FrameSize size)
    {
        return bySize(size, 20, 40, 80);
    }

    /** What one beat of so many takes of a total, the beats together taking exactly all of it. */
    public static int share(int total, int beats, int beat)
    {
        return (int) ((long) total * (beat + 1) / beats - (long) total * beat / beats);
    }

    private static int bySize(FrameSize size, int small, int medium, int large)
    {
        return switch (size)
        {
            case SMALL -> small;
            case MEDIUM -> medium;
            case LARGE -> large;
        };
    }
}
