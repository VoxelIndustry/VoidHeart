package net.voxelindustry.voidheart.common.content.glebe;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A strain's genes: two alleles at each locus, one from each parent. The dominant one of the two is expressed and the other carried hidden. Only expressed
 * alleles weigh, and the weight sets the strain's vigour, which both its reach and its pace follow.
 *
 * @param first  per locus, by {@link Locus} ordinal
 * @param second per locus, by {@link Locus} ordinal
 */
public record Genome(Allele[] first, Allele[] second)
{
    /** A breach's flesh, a rival no breeding gives: light enough to spread at full pace, and devouring. Its reach is the breach's, not its own. */
    public static final Genome BREACH_FLESH = pure(Allele.CARPET, Allele.RUNNER, Allele.SEEP, Allele.NOTHING, Allele.INERT, Allele.DEVOURS, Allele.FIXED);

    public Genome
    {
        if (first.length != Locus.values().length || second.length != Locus.values().length)
            throw new IllegalArgumentException("A genome holds two alleles at each of the " + Locus.values().length + " loci");
        for (var locus : Locus.values())
        {
            if (first[locus.ordinal()].locus != locus || second[locus.ordinal()].locus != locus)
                throw new IllegalArgumentException("Allele at the wrong locus " + locus);
        }
        first = first.clone();
        second = second.clone();
    }

    /** A strain carrying the same allele twice at each locus, given in any order. */
    public static Genome pure(Allele... alleles)
    {
        var pair = pairs(alleles);
        return new Genome(pair, pair);
    }

    /** A strain expressing the first alleles and carrying the hidden ones, each given in any order and filled with the expressed where left out. */
    public static Genome carrying(Allele[] expressed, Allele... hidden)
    {
        var first = pairs(expressed);
        var second = first.clone();
        for (var allele : hidden)
            second[allele.locus.ordinal()] = allele;
        return new Genome(first, second);
    }

    private static Allele[] pairs(Allele... alleles)
    {
        var at = new Allele[Locus.values().length];
        for (var allele : alleles)
            at[allele.locus.ordinal()] = allele;
        for (var locus : Locus.values())
        {
            if (at[locus.ordinal()] == null)
                at[locus.ordinal()] = Allele.of(locus).getFirst();
        }
        return at;
    }

    public Allele expressed(Locus locus)
    {
        var a = first[locus.ordinal()];
        var b = second[locus.ordinal()];
        return a.dominantOver(b) ? a : b;
    }

    public Allele hidden(Locus locus)
    {
        var a = first[locus.ordinal()];
        var b = second[locus.ordinal()];
        return a.dominantOver(b) ? b : a;
    }

    /** What the expressed alleles weigh together. */
    public int weight()
    {
        int weight = 0;
        for (var locus : Locus.values())
            weight += expressed(locus).weight;
        return weight;
    }

    /** One at a light weight, halving for every {@link GlebeBalance#HALVING_WEIGHT} past it. */
    public double vigour()
    {
        return Math.pow(0.5, Math.max(0, weight() - GlebeBalance.LIGHT_WEIGHT) / GlebeBalance.HALVING_WEIGHT);
    }

    /** How quickly the strain spreads: one at a light weight, halving for every {@link GlebeBalance#PACE_HALVING_WEIGHT} past it. */
    public double pace()
    {
        return Math.pow(0.5, Math.max(0, weight() - GlebeBalance.LIGHT_WEIGHT) / GlebeBalance.PACE_HALVING_WEIGHT);
    }

    /** Whether it is the one plant it is set as: it never spreads, sports or crosses, at the bench or in a hedge. */
    public boolean barren()
    {
        return expressed(Locus.STEADINESS) == Allele.BARREN;
    }

    /** The most cells a lineage founded by this strain holds. */
    public int reach()
    {
        if (barren())
            return 1;
        return Math.max(GlebeBalance.LEAST_REACH, (int) Math.round(GlebeBalance.FULL_REACH * vigour()));
    }

    /** A child of two strains, taking one allele at each locus from each parent. */
    public static Genome cross(Genome mother, Genome father, RandomGenerator random)
    {
        var first = new Allele[Locus.values().length];
        var second = new Allele[Locus.values().length];
        for (var locus : Locus.values())
        {
            int index = locus.ordinal();
            first[index] = random.nextBoolean() ? mother.first[index] : mother.second[index];
            second[index] = random.nextBoolean() ? father.first[index] : father.second[index];
        }
        return new Genome(first, second);
    }

    /** This strain with one allele at one locus turned to another that breeding can give. */
    public Genome sport(RandomGenerator random)
    {
        var locus = Locus.values()[random.nextInt(Locus.values().length)];
        List<Allele> choices = Allele.bred(locus);
        boolean firstSlot = random.nextBoolean();
        var current = (firstSlot ? first : second)[locus.ordinal()];
        var others = choices.stream().filter(allele -> allele != current).toList();
        var turned = others.get(random.nextInt(others.size()));
        return with(locus, turned, firstSlot);
    }

    /** This strain breeding true for another allele, as a sport the place asked for does, so it always shows. */
    public Genome bent(Allele allele)
    {
        return with(allele.locus, allele, true).with(allele.locus, allele, false);
    }

    /** This strain hiding another allele behind the one it shows, which must be dominant over it. */
    public Genome hiding(Allele allele)
    {
        int index = allele.locus.ordinal();
        if (!expressed(allele.locus).dominantOver(allele))
            throw new IllegalArgumentException(allele + " would show over " + expressed(allele.locus));
        return with(allele.locus, allele, !first[index].dominantOver(second[index]));
    }

    /** This strain as it grows where Teeming lies dormant: a plain Drifting one, if it shows it. */
    public Genome dormant()
    {
        return expressed(Locus.STEADINESS) == Allele.TEEMING ? bent(Allele.DRIFTING) : this;
    }

    /** This strain with one of the two alleles at a locus replaced. */
    public Genome with(Locus locus, Allele allele, boolean firstSlot)
    {
        if (allele.locus != locus)
            throw new IllegalArgumentException(allele + " doesn't sit at " + locus);
        var first = this.first.clone();
        var second = this.second.clone();
        (firstSlot ? first : second)[locus.ordinal()] = allele;
        return new Genome(first, second);
    }

    /** This strain breeding true for what it shows, carrying nothing else: what it looks like, whatever it hides. */
    public Genome shown()
    {
        var shown = new Allele[Locus.values().length];
        for (var locus : Locus.values())
            shown[locus.ordinal()] = expressed(locus);
        return new Genome(shown, shown);
    }

    /** The same strain is the same two alleles at each locus, whichever parent each came from, so its scions stack and bear one name. */
    @Override
    public boolean equals(Object other)
    {
        if (!(other instanceof Genome genome))
            return false;
        for (var locus : Locus.values())
        {
            if (expressed(locus) != genome.expressed(locus) || hidden(locus) != genome.hidden(locus))
                return false;
        }
        return true;
    }

    @Override
    public int hashCode()
    {
        int hash = 0;
        for (var locus : Locus.values())
            hash = (hash * 31 + expressed(locus).hashCode()) * 31 + hidden(locus).hashCode();
        return hash;
    }

    @Override
    public String toString()
    {
        var text = new StringBuilder("Genome[");
        for (var locus : Locus.values())
        {
            if (locus.ordinal() > 0)
                text.append(", ");
            text.append(expressed(locus));
            if (hidden(locus) != expressed(locus))
                text.append('/').append(hidden(locus));
        }
        return text.append(']').toString();
    }
}
