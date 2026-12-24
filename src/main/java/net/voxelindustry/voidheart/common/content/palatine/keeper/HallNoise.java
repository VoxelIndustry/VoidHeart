package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * How far each noise carries through the halls to a keeper that goes by its ears, in blocks. Stillness and a careful step carry nowhere. Pure and unit tested.
 */
public enum HallNoise
{
    /** A sneaking foot, or none. */
    HUSHED(0),
    STEP(18),
    LANDING(26),
    SPRINT(38),
    /** Something thrown or loosed coming down, whoever threw it: what a keeper can be led off by. */
    CLATTER(40),
    HAND(24),
    BREAKING(40),
    BLOW(44),
    BLAST(80);

    private final double reach;

    HallNoise(double reach)
    {
        this.reach = reach;
    }

    public double reach()
    {
        return reach;
    }

    /** What a foot set down sounds like: nothing sneaking, whether or not it is also hurrying. */
    public static HallNoise step(boolean sneaking, boolean sprinting)
    {
        if (sneaking)
            return HUSHED;
        return sprinting ? SPRINT : STEP;
    }

    public boolean carries(double distanceSquared)
    {
        return reach > 0 && distanceSquared <= reach * reach;
    }
}
