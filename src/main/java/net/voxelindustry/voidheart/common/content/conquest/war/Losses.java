package net.voxelindustry.voidheart.common.content.conquest.war;

public enum Losses
{
    A_QUARTER(0.75, 0.9),
    HALF(0.5, 1.3),
    TO_THE_LAST(0, 2.2);

    final double leftAsItBreaks;
    /** How many times its own strength it goes up against. */
    final double daring;

    Losses(double leftAsItBreaks, double daring)
    {
        this.leftAsItBreaks = leftAsItBreaks;
        this.daring = daring;
    }
}
