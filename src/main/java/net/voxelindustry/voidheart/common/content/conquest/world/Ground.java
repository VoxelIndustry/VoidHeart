package net.voxelindustry.voidheart.common.content.conquest.world;

public enum Ground
{
    PLAIN(12, 1),
    COAST(10, 1.1),
    FOREST(8, 1.3),
    HILLS(8, 1.5),
    PASS(4, 1.3),
    MARSH(8, 1.7),
    WATER(6, 2);

    /** In widths of a Small body, on each side of a fight. */
    public final int    frontage;
    public final double slowness;

    Ground(int frontage, double slowness)
    {
        this.frontage = frontage;
        this.slowness = slowness;
    }

    public boolean steep()
    {
        return this == HILLS || this == PASS;
    }

    public boolean wet()
    {
        return this == MARSH || this == WATER;
    }
}
