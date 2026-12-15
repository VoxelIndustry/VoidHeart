package net.voxelindustry.voidheart.common.energy;

/**
 * Anything that stores void energy, such as a rubrum construct or a machine's buffer. The network finds holders inside its fields.
 */
public interface IVoidHolder
{
    long stored();

    long capacity();

    /**
     * The most a single insert or extract moves.
     */
    long maxRate();

    /**
     * The most a single insert moves, for a holder that takes in at another rate than it gives out.
     */
    default long maxRateIn()
    {
        return maxRate();
    }

    /**
     * The most a single extract moves.
     */
    default long maxRateOut()
    {
        return maxRate();
    }

    /**
     * Returns how much was, or with simulate would be, accepted.
     */
    long insert(long amount, boolean simulate);

    /**
     * Returns how much was, or with simulate would be, taken out.
     */
    long extract(long amount, boolean simulate);

    /**
     * Loses everything it holds at once, past any rate, as a failed reactor's pulse takes it. Holders whose rate limits a draw override this.
     */
    default void discharge()
    {
        for (int tries = 0; tries < 64 && stored() > 0; tries++)
            if (extract(stored(), false) <= 0)
                return;
    }
}
