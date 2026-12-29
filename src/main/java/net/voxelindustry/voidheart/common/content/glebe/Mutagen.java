package net.voxelindustry.voidheart.common.content.glebe;

/**
 * What a mutagen does to a child at the Grafting Bench: it forces one locus to one allele, both of its slots, so the child shows it and carries nothing
 * else there. It may miss, more often the heavier the child, and then the child stays as crossed. A Strand of Creation and Fallow Salt never miss. Pure, and
 * unit tested.
 */
public final class Mutagen
{
    private Mutagen()
    {
    }

    /** The odds a mutagen misses on this child: none at a light weight, rising with each point past it to {@link GlebeBalance#MUTAGEN_MISS_MOST}. */
    public static double missOdds(Genome child)
    {
        int past = Math.max(0, child.weight() - GlebeBalance.LIGHT_WEIGHT);
        return Math.min(GlebeBalance.MUTAGEN_MISS_MOST, past * GlebeBalance.MUTAGEN_MISS_PER_WEIGHT);
    }

    /**
     * The child forced to show the allele, or the child unchanged when the roll misses.
     *
     * @param roll     a draw in [0, 1)
     * @param sureFire whether it never misses, as a strand's choice and Barren
     */
    public static Genome force(Genome child, Allele allele, double roll, boolean sureFire)
    {
        if (!allele.bred && allele != Allele.BARREN)
            throw new IllegalArgumentException(allele + " can't be bred");
        if (!sureFire && roll < missOdds(child))
            return child;
        return child.with(allele.locus, allele, true).with(allele.locus, allele, false);
    }

    /** The next bred allele after the given one at its locus, wrapping, as a strand's choice steps through them; the first when given none. */
    public static Allele nextChoice(Locus locus, @org.jspecify.annotations.Nullable Allele current)
    {
        var bred = Allele.bred(locus);
        if (current == null || current.locus != locus)
            return bred.getFirst();
        return bred.get((bred.indexOf(current) + 1) % bred.size());
    }
}
