package net.voxelindustry.voidheart.common.content.glebe;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/** The plain strains cut from void-touched weeds: carpets with few alleles, light enough to spread wide and quick. */
public final class WildStock
{
    static final Map<Locus, List<Allele>> POOLS = new EnumMap<>(Map.of(
            Locus.HABIT, List.of(Allele.CARPET),
            Locus.SPREAD, List.of(Allele.RUNNER, Allele.BUD),
            Locus.FEED, List.of(Allele.LIGHT, Allele.LEY, Allele.WATER, Allele.DARK),
            Locus.YIELD, List.of(Allele.NOTHING, Allele.GLOW, Allele.FRUIT),
            Locus.TEMPER, List.of(Allele.INERT, Allele.SNARING),
            Locus.RIVALRY, List.of(Allele.YIELDS, Allele.HOLDS),
            Locus.STEADINESS, List.of(Allele.DRIFTING, Allele.FIXED)));

    /** The strain a scion holds when nothing says otherwise. */
    public static final Genome PLAIN = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);

    private WildStock()
    {
    }

    /** A strain cut from a weed, drawing both alleles at each locus from the wild pools. */
    public static Genome cut(RandomGenerator random)
    {
        var first = new Allele[Locus.values().length];
        var second = new Allele[Locus.values().length];
        for (var locus : Locus.values())
        {
            var pool = POOLS.get(locus);
            first[locus.ordinal()] = pool.get(random.nextInt(pool.size()));
            second[locus.ordinal()] = pool.get(random.nextInt(pool.size()));
        }
        return new Genome(first, second);
    }
}
