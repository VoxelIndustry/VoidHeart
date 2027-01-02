package net.voxelindustry.voidheart.common.content.conquest.world;

public enum WorldSize
{
    SMALL(24, 96, 1),
    MIDDLING(44, 128, 1),
    GRAND(60, 152, 2);

    public final int territories;
    /** Cells along each side of the square the land is drawn in. */
    public final int span;
    public final int strengths;

    WorldSize(int territories, int span, int strengths)
    {
        this.territories = territories;
        this.span = span;
        this.strengths = strengths;
    }
}
