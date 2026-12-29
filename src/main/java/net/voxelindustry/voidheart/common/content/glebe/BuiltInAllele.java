package net.voxelindustry.voidheart.common.content.glebe;

/**
 * The mod's own alleles, which code tells apart through {@link Allele#kind()}. Within a locus, one declared earlier is dominant over one declared later.
 */
public enum BuiltInAllele
{
    CARPET(Locus.HABIT, 0),
    CREEPER(Locus.HABIT, 1),
    STALK(Locus.HABIT, 1),
    ROOT(Locus.HABIT, 2),
    CANOPY(Locus.HABIT, 3),

    RUNNER(Locus.SPREAD, 1),
    SESSILE(Locus.SPREAD, 0),
    BUD(Locus.SPREAD, 1),
    RHIZOME(Locus.SPREAD, 2),
    SPORE(Locus.SPREAD, 3),

    LIGHT(Locus.FEED, 0),
    WATER(Locus.FEED, 0),
    DARK(Locus.FEED, 1),
    LEY(Locus.FEED, 1),
    VOID(Locus.FEED, 2),
    SEEP(Locus.FEED, 2),
    CARRION(Locus.FEED, 3),
    /** Black blood, pooled near it or poured over it. */
    BLOOD(Locus.FEED, 3),

    NOTHING(Locus.YIELD, 0),
    GLOW(Locus.YIELD, 1),
    FRUIT(Locus.YIELD, 1),
    SAP(Locus.YIELD, 2),
    ESSENCE(Locus.YIELD, 3),
    SHADE(Locus.YIELD, 3),
    SPORES(Locus.YIELD, 3),
    /** Its ripe cells are heads that strike, far apart from each other; see {@link Glebe#strike}. */
    ARMED(Locus.YIELD, 3),

    INERT(Locus.TEMPER, 0),
    SNARING(Locus.TEMPER, 1),
    SOPORIFIC(Locus.TEMPER, 2),
    THORNED(Locus.TEMPER, 2),
    NOURISHING(Locus.TEMPER, 3),
    HUNGRY(Locus.TEMPER, 3),

    YIELDS(Locus.RIVALRY, 0, 0, 0),
    HOLDS(Locus.RIVALRY, 1, 0, 2),
    SYMBIONT(Locus.RIVALRY, 2, 0, 1),
    OVERGROWS(Locus.RIVALRY, 2, 2, 1),
    PARASITIC(Locus.RIVALRY, 3, 2, 0),
    DEVOURS(Locus.RIVALRY, 0, 3, 2, false),

    DRIFTING(Locus.STEADINESS, 0),
    WILD(Locus.STEADINESS, 0),
    FIXED(Locus.STEADINESS, 1),
    /** One plant and no more, which Fallow Salt alone forces; see {@link Genome#barren}. */
    BARREN(Locus.STEADINESS, 0, 0, 0, false),
    /** What a garden of many strains slips into its sports and hedge crosses, and nothing else gives; see {@link Glebe#teems}. */
    TEEMING(Locus.STEADINESS, -4, 0, 0, false);

    final Locus   locus;
    final int     weight;
    final int     attack;
    final int     defence;
    final boolean bred;

    BuiltInAllele(Locus locus, int weight)
    {
        this(locus, weight, 0, 0, true);
    }

    BuiltInAllele(Locus locus, int weight, int attack, int defence)
    {
        this(locus, weight, attack, defence, true);
    }

    BuiltInAllele(Locus locus, int weight, int attack, int defence, boolean bred)
    {
        this.locus = locus;
        this.weight = weight;
        this.attack = attack;
        this.defence = defence;
        this.bred = bred;
    }
}
