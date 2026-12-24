package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a graft of two strains may look like, from the genes its gardener knows of: the genes that may show at each locus, the plants they make together,
 * and the loci where a parent may hide something yet unknown, which may show in the child too. It says nothing of how likely any is. Pure, and unit
 * tested.
 *
 * @param shows    per locus, the genes known to be able to show, the most dominant first
 * @param looks    a strain breeding true for each plant that can be told apart by its looks, no more than {@link #MOST_LOOKS}
 * @param cut      whether there are more such plants than that
 * @param unknown  the loci where something not yet known may show
 */
public record Prospects(Map<Locus, List<Allele>> shows, List<Genome> looks, boolean cut, Set<Locus> unknown)
{
    static final int MOST_LOOKS = 128;

    /** The loci a plant's looks tell of. */
    private static final Set<Locus> LOOKS = EnumSet.of(Locus.HABIT, Locus.SPREAD, Locus.FEED, Locus.YIELD, Locus.TEMPER);

    /**
     * @param forces   the gene a mutagen laid with them forces, or null for none
     * @param sureFire whether that mutagen never misses
     */
    public static Prospects of(Herbal herbal, Genome mother, Genome father, boolean seesHidden, @Nullable Allele forces, boolean sureFire)
    {
        var shows = new EnumMap<Locus, List<Allele>>(Locus.class);
        var unknown = EnumSet.noneOf(Locus.class);
        // The most a child's gene may weigh at each locus, and the most one not known of may
        var heaviest = new EnumMap<Locus, Integer>(Locus.class);
        var guessed = new EnumMap<Locus, Integer>(Locus.class);
        for (var locus : Locus.values())
        {
            var ofMother = herbal.hidden(mother, locus, seesHidden);
            var ofFather = herbal.hidden(father, locus, seesHidden);
            var may = new LinkedHashSet<Allele>();
            for (var egg : genes(mother.expressed(locus), ofMother))
                for (var pollen : genes(father.expressed(locus), ofFather))
                    may.add(egg.dominantOver(pollen) ? egg : pollen);
            if (surprises(ofMother, ofFather, may) || surprises(ofFather, ofMother, may))
                unknown.add(locus);
            guessed.put(locus, unknown.contains(locus) ? Math.max(heaviest(ofMother.may()), heaviest(ofFather.may())) : 0);
            heaviest.put(locus, Math.max(heaviest(may), guessed.get(locus)));
            shows.put(locus, ordered(may));
        }
        Predicate<Allele[]> comes = look -> true;
        if (forces != null)
        {
            // A child too light for the mutagen to miss, as far as is known, never keeps another gene there
            int beside = heaviest.values().stream().mapToInt(weight -> weight).sum() - heaviest.get(forces.locus);
            var may = new LinkedHashSet<>(shows.get(forces.locus));
            may.removeIf(gene -> sureFire || beside + gene.weight <= GlebeBalance.LIGHT_WEIGHT);
            may.add(forces);
            shows.put(forces.locus, ordered(may));
            if (sureFire || beside + guessed.get(forces.locus) <= GlebeBalance.LIGHT_WEIGHT)
                unknown.remove(forces.locus);
            if (LOOKS.contains(forces.locus))
                comes = look -> look[forces.locus.ordinal()] == forces || heaviest(look, heaviest) > GlebeBalance.LIGHT_WEIGHT;
        }
        var looks = looks(shows, comes);
        return new Prospects(shows, looks.stream().limit(MOST_LOOKS).map(Genome::pure).toList(), looks.size() > MOST_LOOKS, unknown);
    }

    /** The most a child of those looks may weigh, by what is known of the genes its looks don't tell of. */
    private static int heaviest(Allele[] look, Map<Locus, Integer> heaviest)
    {
        int weight = 0;
        for (var locus : Locus.values())
            weight += LOOKS.contains(locus) ? look[locus.ordinal()].weight : heaviest.get(locus);
        return weight;
    }

    private static int heaviest(Collection<Allele> genes)
    {
        return genes.stream().mapToInt(gene -> gene.weight).max().orElse(0);
    }

    private static List<Allele> ordered(Collection<Allele> genes)
    {
        return genes.stream().sorted((one, other) -> one == other ? 0 : one.dominantOver(other) ? -1 : 1).toList();
    }

    private static Set<Allele> genes(Allele shown, Herbal.Hidden hidden)
    {
        var genes = new LinkedHashSet<Allele>();
        genes.add(shown);
        if (hidden.gene() != null)
            genes.add(hidden.gene());
        return genes;
    }

    /** Whether a gene one parent may hide, but isn't known to, could show over some gene the other may give, beyond what is known to show. */
    private static boolean surprises(Herbal.Hidden parent, Herbal.Hidden other, Set<Allele> known)
    {
        if (parent.gene() != null)
            return false;
        for (var gene : parent.may())
        {
            if (known.contains(gene))
                continue;
            for (var beside : other.may())
                if (gene.dominantOver(beside))
                    return true;
        }
        return false;
    }

    /** Every plant those genes make together that may come. */
    private static List<Allele[]> looks(Map<Locus, List<Allele>> shows, Predicate<Allele[]> comes)
    {
        var looks = new ArrayList<Allele[]>();
        looks.add(new Allele[Locus.values().length]);
        for (var locus : Locus.values())
        {
            var genes = LOOKS.contains(locus) ? shows.get(locus) : shows.get(locus).subList(0, 1);
            var grown = new ArrayList<Allele[]>();
            for (var gene : genes)
            {
                for (var look : looks)
                {
                    var with = look.clone();
                    with[locus.ordinal()] = gene;
                    grown.add(with);
                }
            }
            looks = grown;
        }
        return looks.stream().filter(comes).toList();
    }
}
