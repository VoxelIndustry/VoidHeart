package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What a canopy's trunk holds of the fruit or sap its leaves bear ({@link Harmony#LARDER_TRUNK}): of one kind at a time, as much as a stack of it, and
 * for sap the empty bottles put in to draw it off. Pure, and unit tested.
 *
 * @param from a strain bearing what it holds, which says what kind that is; whatever it was once it holds none
 */
public record TrunkLarder(Genome from, int held, int bottles)
{
    static final TrunkLarder EMPTY = new TrunkLarder(WildStock.PLAIN, 0, 0);

    public TrunkLarder
    {
        held = Math.clamp(held, 0, GlebeBalance.LARDER_HOLDS);
        bottles = Math.clamp(bottles, 0, GlebeBalance.LARDER_BOTTLES);
    }

    public boolean isEmpty()
    {
        return held == 0 && bottles == 0;
    }

    public boolean full()
    {
        return held >= GlebeBalance.LARDER_HOLDS;
    }

    /** Whether it holds sap, which only comes out into bottles. */
    public boolean sap()
    {
        return held > 0 && from.expressed(Locus.YIELD) == Allele.SAP;
    }

    /** Whether it holds enough for its trunk to swell. */
    boolean swells()
    {
        return held * 2 >= GlebeBalance.LARDER_HOLDS;
    }

    /** How much more of what a strain bears it would take: none while it still holds something else. */
    int room(Genome strain)
    {
        return held == 0 || alike(strain) ? GlebeBalance.LARDER_HOLDS - held : 0;
    }

    private boolean alike(Genome strain)
    {
        var yield = strain.expressed(Locus.YIELD);
        if (from.expressed(Locus.YIELD) != yield)
            return false;
        return yield == Allele.SAP ? SapTemper.of(from) == SapTemper.of(strain) : FruitTaste.of(from) == FruitTaste.of(strain);
    }

    /** It with more of what a strain bears, as much as it has room for. */
    TrunkLarder filled(Genome strain, int more)
    {
        int taken = Math.min(more, room(strain));
        return taken <= 0 ? this : new TrunkLarder(held == 0 ? strain : from, held + taken, bottles);
    }

    TrunkLarder less(int taken)
    {
        return new TrunkLarder(from, held - taken, bottles);
    }

    TrunkLarder withBottles(int bottles)
    {
        return new TrunkLarder(from, held, bottles);
    }
}
