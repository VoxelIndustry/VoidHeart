package net.voxelindustry.voidheart.common.content.creation;

/**
 * The Stasis Field's numbers.
 */
public final class StasisBalance
{
    /** How many strands and threads one field holds. */
    public static final int CAPACITY             = 64;
    /** How often it works, in ticks: it pays, slows what it holds and draws from its hoard once a period. */
    public static final int PERIOD               = 20;
    /** The void energy a working period draws from the field round it: two a tick. */
    public static final int ENERGY_PER_PERIOD    = 40;
    /** The Stillness a working period burns: a relay's trickle keeps it, and a full tank lasts over half an hour. */
    public static final int STILLNESS_PER_PERIOD = 1;
    public static final int STILLNESS_CAPACITY   = 2_000;

    private StasisBalance()
    {
    }
}
