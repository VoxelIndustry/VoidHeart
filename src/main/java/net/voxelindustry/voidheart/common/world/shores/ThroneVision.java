package net.voxelindustry.voidheart.common.world.shores;

/**
 * The vision at the Precentor's fall, timed from the game time it began. Haze gathers over the faint three-peaked shape, then parts down its middle,
 * its two banks drawing aside and thinning away as the great throne looms up behind them until it stands close and huge in the southern sky. It holds
 * there; then the banks draw together over it again, it is gone behind them, and they thin away on the faint shape come back. Every client in the Shores
 * draws it from the same start.
 */
public final class ThroneVision
{
    /** No vision. */
    public static final long  NONE    = Long.MIN_VALUE;
    /** How long it is seen, from the haze gathering to its closing again. */
    public static final int   LENGTH  = 600;
    /** How long the haze takes to gather over the faint shape. */
    public static final int   GATHER  = 20;
    /** How long the haze takes to part once gathered, and to close again at the end. */
    public static final int   PART    = 100;
    public static final int   CLOSE   = 100;
    /** How far through parting or closing the banks have drawn fully aside or together: they lead, so the throne is never seen past their edges. */
    public static final float LEAD    = 0.8F;
    /** How long the throne takes to loom from the faint shape's size to its closest, from when the haze starts to part. */
    public static final int   GROW    = 140;
    /** How many times the faint shape's size it stands at its closest. */
    public static final float FULL    = 6;
    /** How long the haze takes to thin away on the faint shape once closed. */
    public static final int   RETURN  = 60;

    private ThroneVision()
    {
    }

    /** How long since the vision began at a game time, or a negative age for none. */
    public static double age(long from, double now)
    {
        return from == NONE ? -1 : now - from;
    }

    public static boolean showing(long from, double now)
    {
        double age = age(from, now);
        return age >= 0 && age < LENGTH;
    }

    /** How much of the throne has come out of the haze, from 0 none to 1 all of it. */
    public static float parted(long from, double now)
    {
        double age = age(from, now);
        if (age < GATHER || age >= LENGTH)
            return 0;
        if (age < GATHER + PART)
            return smooth((age - GATHER) / PART);
        if (age > LENGTH - CLOSE)
            return smooth((LENGTH - age) / CLOSE);
        return 1;
    }

    /** How far the haze's two banks have drawn aside, from 0 together over the middle to 1 clear of the throne. */
    public static float apart(long from, double now)
    {
        double age = age(from, now);
        if (age < GATHER || age >= LENGTH)
            return 0;
        if (age < GATHER + PART)
            return smooth((age - GATHER) / (PART * LEAD));
        if (age > LENGTH - CLOSE)
            return smooth((LENGTH - CLOSE * (1 - LEAD) - age) / (CLOSE * LEAD));
        return 1;
    }

    /** How thick the haze's banks are: gathering, thinning away as they draw aside and back as they draw together, then thinning on the faint shape. */
    public static float haze(long from, double now)
    {
        double age = age(from, now);
        if (age < 0)
            return 0;
        if (age < GATHER)
            return smooth(age / GATHER);
        if (age < LENGTH)
            return 1 - smooth((apart(from, now) - 0.5) * 2);
        return 1 - smooth((age - LENGTH) / RETURN);
    }

    /**
     * How many times the faint shape's size the throne stands, looming quickly at first and settling at its closest; once it is gone, the haze closed
     * over it draws back to the faint shape's size as it thins.
     */
    public static float scale(long from, double now)
    {
        double age = age(from, now);
        if (age >= LENGTH && age < LENGTH + RETURN)
            return FULL - (FULL - 1) * smooth((age - LENGTH) / RETURN);
        if (age < GATHER || age >= LENGTH)
            return 1;
        double t = Math.min(1, (age - GATHER) / GROW);
        double eased = 1 - Math.pow(1 - t, 3);
        return (float) (1 + (FULL - 1) * eased);
    }

    /** How much of the faint shape shows: whole until the haze gathers over it, gone while the vision lasts, and back once the haze has closed. */
    public static float farShape(long from, double now)
    {
        double age = age(from, now);
        if (age < 0)
            return 1;
        if (age < GATHER)
            return 1 - smooth(age / GATHER);
        if (age < LENGTH)
            return 0;
        return (float) Math.min(1, (age - LENGTH) / RETURN);
    }

    private static float smooth(double t)
    {
        double clamped = Math.clamp(t, 0, 1);
        return (float) (clamped * clamped * (3 - 2 * clamped));
    }
}
