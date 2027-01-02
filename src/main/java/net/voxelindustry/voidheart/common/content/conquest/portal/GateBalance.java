package net.voxelindustry.voidheart.common.content.conquest.portal;

public final class GateBalance
{
    public static final int LEAST_WIDE = 2, LEAST_TALL = 3;
    public static final int ABREAST = 4, TWO_SQUADS = 8;

    /** Essence each open block passes in a tick, half of it Void and half what the land lacks. */
    public static final int PASSES = 2;
    public static final int STORES_SECONDS = 30 * 60;

    public static final int PAYS = 10, PAYS_EVERY_SECONDS = 60;

    public static final int HOLD = 54;
    public static final int SURE_WITHIN_TICKS = 200;
    public static final int TOLD_AFTER_SECONDS = 10 * 60;

    private GateBalance()
    {
    }

    /** Essence an opening passes in a second. */
    public static int pour(int blocks)
    {
        return blocks * PASSES * 20;
    }
}
