package net.voxelindustry.voidheart.common.content.shatterforge;

/**
 * How fast a Shatter Forge runs and what void energy it draws for it, guesses to tune from play.
 * <p>
 * A recipe that draws power takes its {@code power} in VE a tick at the forge's own pace. Overclocked, a forge runs
 * {@link #speed(int)} times as fast, and every step doubles the energy a craft costs on top of that: a tick draws its base times the speed times
 * {@code 2^step}. A recipe drawing none of its own counts {@link #BASE_DRAW} as its base once overclocked.
 * <pre>
 * step   speed  energy per craft   unpowered VE/t   32 VE/t recipe
 * 0      1      1x                 0                32
 * 1      1.5    2x                 24               96
 * 2      2      4x                 64               256
 * 3      3      8x                 192              768
 * </pre>
 */
public final class ForgeOverclock
{
    /** Times the forge's own pace each step runs at: off, half again, twice, three times. */
    private static final double[] SPEED = {1, 1.5, 2, 3};

    /** VE a tick that a craft drawing no power of its own counts as its base once overclocked. */
    public static final long BASE_DRAW = 8;

    /** Pairs from which a recipe draws power of its own: the largest builds' crafts. */
    public static final int POWERED_PAIRS = 7;

    /** VE a tick the recipes of {@link #POWERED_PAIRS} or more draw at the forge's own pace. */
    public static final long POWERED_DRAW = 32;

    /** The highest step any forge reaches. */
    public static final int MAX_STEP = SPEED.length - 1;

    private ForgeOverclock()
    {
    }

    public static double speed(int step)
    {
        return SPEED[clamp(step)];
    }

    /**
     * @return what the step adds to the forge's pace, in percent, for what the forge tells its user
     */
    public static int percent(int step)
    {
        return (int) Math.round((speed(step) - 1) * 100);
    }

    /**
     * @param power the recipe's own draw, 0 when it draws none
     * @return the void energy a working tick draws, 0 when nothing is to be paid
     */
    public static long tickDraw(long power, int step)
    {
        step = clamp(step);
        var base = power > 0 ? power : step == 0 ? 0 : BASE_DRAW;
        return Math.round(base * speed(step) * (1L << step));
    }

    /**
     * @return the step after this one on a forge reaching maxStep, back to off after the last
     */
    public static int next(int step, int maxStep)
    {
        return step >= maxStep ? 0 : step + 1;
    }

    /**
     * Turns a pace into whole ticks of progress, carrying what is left to the next tick.
     */
    public static final class Pace
    {
        private double carried;

        /**
         * @return the whole ticks of progress this tick makes at the given speed
         */
        public int advance(double speed)
        {
            carried += speed;
            var whole = (int) Math.floor(carried + 1e-9);
            carried -= whole;
            return whole;
        }

        public double carried()
        {
            return carried;
        }

        public void reset()
        {
            carried = 0;
        }

        public void set(double carried)
        {
            this.carried = carried;
        }
    }

    private static int clamp(int step)
    {
        return Math.max(0, Math.min(MAX_STEP, step));
    }
}
