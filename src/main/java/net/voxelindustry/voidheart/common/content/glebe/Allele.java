package net.voxelindustry.voidheart.common.content.glebe;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Every allele a strain can carry. Within a locus, an allele declared earlier is dominant over one declared later, so the plain alleles show and the rich
 * ones hide until two parents both carry them. An allele's weight counts against its strain's vigour only while it is expressed.
 *
 * @param bred whether crossing, sports and mutagens can ever give it; a breach's flesh carries alleles nothing else can
 */
public enum Allele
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
    FIXED(Locus.STEADINESS, 1);

    private static final Map<Locus, List<Allele>> BY_LOCUS = new EnumMap<>(Locus.class);
    private static final Map<Locus, List<Allele>> BRED     = new EnumMap<>(Locus.class);

    static
    {
        for (var locus : Locus.values())
        {
            BY_LOCUS.put(locus, new ArrayList<>());
            BRED.put(locus, new ArrayList<>());
        }
        for (var allele : values())
        {
            BY_LOCUS.get(allele.locus).add(allele);
            if (allele.bred)
                BRED.get(allele.locus).add(allele);
        }
    }

    public final Locus   locus;
    public final int     weight;
    /** How hard a rivalry allele presses into another strain's cells. */
    public final int     attack;
    /** How hard a rivalry allele holds its own cells. */
    public final int     defence;
    public final boolean bred;

    Allele(Locus locus, int weight)
    {
        this(locus, weight, 0, 0, true);
    }

    Allele(Locus locus, int weight, int attack, int defence)
    {
        this(locus, weight, attack, defence, true);
    }

    Allele(Locus locus, int weight, int attack, int defence, boolean bred)
    {
        this.locus = locus;
        this.weight = weight;
        this.attack = attack;
        this.defence = defence;
        this.bred = bred;
    }

    /** Whether this allele shows over the other when both sit at one locus. */
    public boolean dominantOver(Allele other)
    {
        return ordinal() <= other.ordinal();
    }

    public static List<Allele> of(Locus locus)
    {
        return BY_LOCUS.get(locus);
    }

    /** The alleles of a locus that breeding can give. */
    public static List<Allele> bred(Locus locus)
    {
        return BRED.get(locus);
    }
}
