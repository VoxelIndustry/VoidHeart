package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a graft of two strains may look like, from the genes its gardener knows of: the genes that may show at each locus, the plants they make together,
 * and the loci where a parent may hide something yet unknown, which may show in the child too. It says nothing of how likely any is. Pure, and unit
 * tested.
 *
 * @param shows    per locus, the genes known to be able to show, the most dominant first
 * @param looks    a strain breeding true for each plant that can be told apart by its looks, no more than {@link #MOST_LOOKS}
 * @param unknown  the loci where something not yet known may show
 */
public record Prospects(Map<Locus, List<Allele>> shows, List<Genome> looks, Set<Locus> unknown)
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
        for (var locus : Locus.values())
        {
            boolean forced = forces != null && forces.locus == locus;
            if (forced && sureFire)
            {
                shows.put(locus, List.of(forces));
                continue;
            }
            var ofMother = herbal.hidden(mother, locus, seesHidden);
            var ofFather = herbal.hidden(father, locus, seesHidden);
            var may = new LinkedHashSet<Allele>();
            for (var egg : genes(mother.expressed(locus), ofMother))
                for (var pollen : genes(father.expressed(locus), ofFather))
                    may.add(egg.dominantOver(pollen) ? egg : pollen);
            if (surprises(ofMother, ofFather, may) || surprises(ofFather, ofMother, may))
                unknown.add(locus);
            if (forced)
                may.add(forces);
            var ordered = new ArrayList<>(may);
            ordered.sort((one, other) -> one == other ? 0 : one.dominantOver(other) ? -1 : 1);
            shows.put(locus, List.copyOf(ordered));
        }
        return new Prospects(shows, looks(shows), unknown);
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

    private static List<Genome> looks(Map<Locus, List<Allele>> shows)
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
                    if (grown.size() >= MOST_LOOKS)
                        break;
                    var with = look.clone();
                    with[locus.ordinal()] = gene;
                    grown.add(with);
                }
            }
            looks = grown;
        }
        return looks.stream().map(Genome::pure).toList();
    }
}
