package net.voxelindustry.voidheart.common.content.rune;

/**
 * How much a Rune Pedestal pours into the tool over it in one pour, apart from the game: no more than its rate, the room left in the tool, and what the
 * pedestal can pay, in essence for the four essence elements or in void energy for Void.
 */
public final class PedestalPour
{
    private PedestalPour()
    {
    }

    /**
     * The charge poured, from essence held in the pedestal's tank.
     */
    public static int fromEssence(int charge, int capacity, int held)
    {
        return Math.max(0, Math.min(RuneBalance.PEDESTAL_POUR, Math.min(capacity - charge, held)));
    }

    /**
     * The charge poured into a Void rune, from the void energy that could be drawn where the pedestal stands.
     */
    public static int fromVoid(int charge, int capacity, long available)
    {
        long affordable = available / RuneBalance.PEDESTAL_VOID_PER_CHARGE;
        return (int) Math.max(0, Math.min(Math.min(RuneBalance.PEDESTAL_POUR, capacity - charge), affordable));
    }
}
