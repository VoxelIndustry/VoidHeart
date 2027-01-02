package net.voxelindustry.voidheart.common.content.conquest.world;

public enum Site
{
    NONE(12, 1),
    /** A town, a den, a shrine or a stead, as its people live. */
    SETTLEMENT(10, 1.5),
    CITY(8, 2),
    CAPITAL(8, 4);

    public final int    frontage;
    public final double thirst;

    Site(int frontage, double thirst)
    {
        this.frontage = frontage;
        this.thirst = thirst;
    }

    public boolean musters()
    {
        return this != NONE;
    }
}
