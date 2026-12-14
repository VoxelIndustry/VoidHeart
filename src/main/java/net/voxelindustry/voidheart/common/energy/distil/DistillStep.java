package net.voxelindustry.voidheart.common.energy.distil;

/**
 * One tick of one band of a Distilling Pit. The Head asks the grid for what every band asks, shares out what it got in proportion, then runs each
 * band on its share. A band keeps the void energy it was paid toward its next unit as progress, so nothing is lost when a unit straddles ticks or its
 * input runs dry. Pure, and unit tested.
 */
public final class DistillStep
{
    private static final double EPSILON = 1e-9;

    private DistillStep()
    {
    }

    /**
     * What drives a band this tick.
     *
     * @param coils       coils in its walls
     * @param costFactor  the working catalyst's {@link DistillCatalyst#costFactor()}, 1 for none
     * @param taintFactor {@link DistillTaint#factor(float)} of its node, read only by a tainting rung
     */
    public record Band(DistillRung rung, int coils, DistillPace pace, double costFactor, double taintFactor)
    {
        /**
         * Void energy one unit takes.
         */
        public double unitEnergy()
        {
            return rung.energy() * pace.cost() * costFactor;
        }

        /**
         * Most units a tick: its cap at the Steady pace buys this many at the Steady price, times the pace's speed. A catalyst lowers the draw, not the
         * speed.
         */
        public double maxUnits()
        {
            var units = rung.cap(coils) * pace.speed() / rung.energy();
            return rung.tainting() ? units * Math.clamp(taintFactor, 0, 1) : units;
        }

        /**
         * Most void energy a tick.
         */
        public double maxDraw()
        {
            return maxUnits() * unitEnergy();
        }

        /**
         * Units it could make with what it holds and has room for.
         *
         * @param input units of the rung above held, ignored for Stillness
         * @param space room for its own rung
         */
        public long possible(int input, int space)
        {
            if (space <= 0)
                return 0;
            if (rung.input() == 0)
                return space;
            return Math.min(space, Math.max(0, input) / rung.input());
        }
    }

    /**
     * @param made       units of its rung made
     * @param inputTaken units of the rung above used up
     * @param progress   void energy paid toward the next unit
     */
    public record Step(int made, int inputTaken, double progress)
    {
    }

    /**
     * Void energy the band asks this tick: up to its draw cap, and only what finishing the units it could make still needs. A cap with a fraction,
     * such as a catalyst's, is rounded up, so the band never runs slower than its speed and overdraws at most one VE a tick, kept as progress.
     *
     * @param progress void energy paid before toward the next unit
     */
    public static long ask(Band band, int input, int space, double progress)
    {
        var possible = band.possible(input, space);
        if (possible <= 0)
            return 0;

        var needed = possible * band.unitEnergy() - progress;
        if (needed <= EPSILON)
            return 0;
        return (long) Math.max(0, Math.min(Math.ceil(band.maxDraw() - EPSILON), Math.ceil(needed - EPSILON)));
    }

    /**
     * Pays the band its share and makes every unit it has paid for and can make.
     *
     * @param granted void energy shared to it, at most what it asked
     */
    public static Step run(Band band, int input, int space, double progress, long granted)
    {
        var paid = progress + Math.max(0, granted);
        var unitEnergy = band.unitEnergy();
        var made = (int) Math.min(band.possible(input, space), Math.floor((paid + EPSILON) / unitEnergy));
        var left = paid - made * unitEnergy;
        return new Step(made, made * band.rung().input(), left < EPSILON ? 0 : left);
    }

    /**
     * Shares what the grid gave among the bands' asks, in proportion to each ask, the remainder going to the largest fractions and then the shallowest
     * bands. Never gives a band more than it asked, and gives out all that was given up to the asks' sum.
     */
    public static long[] share(long[] asks, long given)
    {
        var total = 0L;
        for (var ask : asks)
            total += Math.max(0, ask);
        var shares = new long[asks.length];
        if (total <= 0 || given <= 0)
            return shares;
        if (given >= total)
        {
            for (int i = 0; i < asks.length; i++)
                shares[i] = Math.max(0, asks[i]);
            return shares;
        }

        var remainders = new long[asks.length];
        var handed = 0L;
        for (int i = 0; i < asks.length; i++)
        {
            var ask = Math.max(0, asks[i]);
            shares[i] = Math.multiplyExact(ask, given) / total;
            remainders[i] = Math.multiplyExact(ask, given) % total;
            handed += shares[i];
        }
        for (var left = given - handed; left > 0; left--)
        {
            var best = -1;
            for (int i = 0; i < asks.length; i++)
                if (shares[i] < Math.max(0, asks[i]) && (best < 0 || remainders[i] > remainders[best]))
                    best = i;
            if (best < 0)
                break;
            shares[best]++;
            remainders[best] = -1;
        }
        return shares;
    }
}
