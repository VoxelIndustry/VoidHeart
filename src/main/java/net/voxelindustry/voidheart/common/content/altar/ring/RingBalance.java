package net.voxelindustry.voidheart.common.content.altar.ring;

/**
 * The numbers of an Accretion Ring, gathered to be tuned together. Pure, so it is unit tested.
 */
public final class RingBalance
{
    /** How many times as fast an altar under a ring draws its ingredients and its essence in, as a Stellar Shatter Forge's last step does. */
    public static final int SPEED = 3;
    /** Void energy the ring takes each tick its altar's rite moves on. A rite waiting on an ingredient or on essence takes none. */
    public static final int DRAW_PER_TICK = 64;

    private RingBalance()
    {
    }

    /**
     * @return ticks an altar takes to draw one ingredient in
     */
    public static int eatingTime(int plainTime, boolean ringed)
    {
        return ringed ? Math.max(1, plainTime / SPEED) : plainTime;
    }

    /**
     * What a machine drawing harder on its sources gets on top of its even share of a route.
     *
     * @param share its even share
     * @param pull  how many shares it draws at once
     * @param room  room it has in all
     * @param spare what the source holds past this route's budget
     */
    public static int extraPull(int share, int pull, int room, int spare)
    {
        return Math.max(0, Math.min(Math.min(share * (pull - 1), room - share), spare));
    }
}
