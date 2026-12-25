package net.voxelindustry.voidheart.common.content.palatine.mask;

/** How hard a blow lands on a foe that never knew its striker was there: many times over, but never by more than so much. Pure and unit tested. */
public final class UnheardBlow
{
    public static final float TIMES = 4;
    /** The most it adds, so what is meant to be fought is still fought. */
    public static final float MOST  = 60;

    private UnheardBlow()
    {
    }

    public static float weigh(float damage)
    {
        return damage + Math.min(MOST, damage * (TIMES - 1));
    }
}
