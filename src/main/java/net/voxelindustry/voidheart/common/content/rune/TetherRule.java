package net.voxelindustry.voidheart.common.content.rune;

/**
 * When an Offering Beam's tether holds and when it gives: it pulses every {@link RuneBalance#TETHER_PULSE_TICKS} for as long as its tempers let it, and breaks
 * the moment its target is gone, out of reach or out of sight, or its giver can no longer pay.
 */
public final class TetherRule
{
    public enum State
    {
        /** Nothing happens this tick. */
        WAITS,
        /** It gives one pulse of health this tick. */
        PULSES,
        /** It is spent or broken, and goes. */
        ENDS
    }

    private TetherRule()
    {
    }

    /**
     * @param age     ticks since it was bound
     * @param lasts   ticks it lasts in all
     * @param reach   how far it stretches before it breaks
     * @param seen    whether nothing solid stands between giver and target
     * @param canPay  whether the giver can pay the pulse due, true between pulses
     */
    public static State at(int age, int lasts, double distance, double reach, boolean targetAlive, boolean seen, boolean canPay)
    {
        if (age >= lasts || !targetAlive || distance > reach || !seen)
            return State.ENDS;
        if (age % RuneBalance.TETHER_PULSE_TICKS != 0)
            return State.WAITS;
        return canPay ? State.PULSES : State.ENDS;
    }

    /** How many pulses a tether of this length gives, if it holds throughout. */
    public static int pulses(int lasts)
    {
        return lasts <= 0 ? 0 : (lasts - 1) / RuneBalance.TETHER_PULSE_TICKS + 1;
    }
}
