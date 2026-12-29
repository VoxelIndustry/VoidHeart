package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What grafts prove of the gene each strain hides. A strain shows the dominant of its two genes at each locus, so the other is that one again or any it
 * hides; every graft then rules some out, since a child takes one gene of each parent's two. What is left is always right: a gene is only ruled out when
 * nothing the grafts showed could have come about with it. Chance is never read into them, so a gene that hasn't come up in fifty grafts is still
 * possible. Pure, and unit tested.
 */
public final class GeneClues
{
    /** Grafts kept to be read again as more comes to light on their strains. What older ones proved stays. */
    static final int MOST_GRAFTS = 64;

    /** @param forced the locus a mutagen forced on the child, which proves nothing of its parents there; null for none */
    public record Graft(Genome mother, Genome father, Genome child, @Nullable Locus forced)
    {
    }

    /** The genes each strain may still hide, only at loci something was ruled out at, the strain least lately grafted first. */
    private final LinkedHashMap<Genome, Map<Locus, List<Allele>>> narrowed = new LinkedHashMap<>(16, 0.75F, true);
    private final ArrayDeque<Graft>                               grafts   = new ArrayDeque<>();

    /**
     * Every gene a strain may hide at a locus for all it shows: the one it shows, and those breeding gives that the shown one hides. One breeding never
     * gives is told by any gardener's eye, though not what it is, so a strain that isn't seen to hide it doesn't.
     */
    static List<Allele> hideable(Genome strain, Locus locus)
    {
        var shown = strain.expressed(locus);
        if (!strain.hidden(locus).bred)
            return List.of(strain.hidden(locus));
        return Allele.of(locus).stream().filter(allele -> allele == shown || allele.bred && shown.dominantOver(allele)).toList();
    }

    /** The genes a strain may still hide at a locus, the one it shows among them while it may breed true. Never empty. */
    public List<Allele> may(Genome strain, Locus locus)
    {
        var known = narrowed.get(strain);
        var left = known == null ? null : known.get(locus);
        return left == null ? hideable(strain, locus) : left;
    }

    /**
     * Reads a graft, and again every one kept that it sheds light on.
     *
     * @return the strains something more is now known of
     */
    public Set<Genome> read(Graft graft)
    {
        var learned = new LinkedHashSet<Genome>();
        if (grafts.contains(graft))
            return learned;
        grafts.addLast(graft);
        while (grafts.size() > MOST_GRAFTS)
            grafts.removeFirst();
        // Touched, so the strains in use are the last forgotten
        narrowed.get(graft.mother());
        narrowed.get(graft.father());
        if (graft.forced() != null)
        {
            // A forced gene fills both of the child's places
            narrow(graft.child(), graft.forced(), Set.of(graft.child().expressed(graft.forced())), learned);
        }
        settle(learned);
        return learned;
    }

    /**
     * Takes it as proven that a strain hides a gene, and reads again every graft kept that it sheds light on.
     *
     * @return the strains something more is now known of
     */
    Set<Genome> prove(Genome strain, Allele hidden)
    {
        var learned = new LinkedHashSet<Genome>();
        narrow(strain, hidden.locus, Set.of(hidden), learned);
        settle(learned);
        return learned;
    }

    /** Weighs every graft kept until none of them rules out more. */
    private void settle(Set<Genome> learned)
    {
        boolean more = true;
        while (more)
        {
            more = false;
            for (var kept : grafts)
                for (var locus : Locus.values())
                    if (locus != kept.forced())
                        more |= weigh(kept, locus, learned);
        }
    }

    /** Keeps, of what a graft's three strains may hide at a locus, only what fits the other two. */
    private boolean weigh(Graft graft, Locus locus, Set<Genome> learned)
    {
        var mother = graft.mother();
        var father = graft.father();
        var child = graft.child();
        boolean selfed = mother.equals(father);
        boolean likeMother = child.equals(mother);
        boolean likeFather = child.equals(father);
        var childMay = may(child, locus);
        var fatherMay = may(father, locus);
        var mothers = new LinkedHashSet<Allele>();
        var fathers = new LinkedHashSet<Allele>();
        var children = new LinkedHashSet<Allele>();
        for (var motherHides : may(mother, locus))
        {
            for (var fatherHides : fatherMay)
            {
                if (selfed && motherHides != fatherHides)
                    continue;
                for (var egg : new Allele[] { mother.expressed(locus), motherHides })
                {
                    for (var pollen : new Allele[] { father.expressed(locus), fatherHides })
                    {
                        boolean eggShows = egg.dominantOver(pollen);
                        var hides = eggShows ? pollen : egg;
                        if ((eggShows ? egg : pollen) != child.expressed(locus) || !childMay.contains(hides)
                            || likeMother && hides != motherHides || likeFather && hides != fatherHides)
                            continue;
                        mothers.add(motherHides);
                        fathers.add(fatherHides);
                        children.add(hides);
                    }
                }
            }
        }
        // Nothing fits: the genes' own order changed since, as an addon's going may do, and this graft proves nothing any more
        if (mothers.isEmpty())
            return false;
        boolean changed = narrow(mother, locus, mothers, learned);
        changed |= narrow(father, locus, fathers, learned);
        return narrow(child, locus, children, learned) | changed;
    }

    private boolean narrow(Genome strain, Locus locus, Set<Allele> fits, Set<Genome> learned)
    {
        var before = may(strain, locus);
        var left = before.stream().filter(fits::contains).toList();
        if (left.isEmpty() || left.size() == before.size())
            return false;
        narrowed.computeIfAbsent(strain, any -> new EnumMap<>(Locus.class)).put(locus, left);
        learned.add(strain);
        return true;
    }

    /** Forgets the strains least lately grafted past a number, but for those to be kept, which don't count towards it. Returns those forgotten. */
    Set<Genome> trim(int most, Predicate<Genome> kept)
    {
        var forgotten = new LinkedHashSet<Genome>();
        long over = narrowed.keySet().stream().filter(kept.negate()).count() - most;
        for (var strains = narrowed.keySet().iterator(); over > 0 && strains.hasNext(); )
        {
            var strain = strains.next();
            if (kept.test(strain))
                continue;
            strains.remove();
            forgotten.add(strain);
            over--;
        }
        return forgotten;
    }

    /** What is left possible for a strain, only at loci something was ruled out at. */
    public Map<Locus, List<Allele>> narrowed(Genome strain)
    {
        var known = narrowed.get(strain);
        return known == null ? Map.of() : Map.copyOf(known);
    }

    List<Genome> strains()
    {
        return new ArrayList<>(narrowed.keySet());
    }

    List<Graft> grafts()
    {
        return List.copyOf(grafts);
    }

    /** Takes what was saved or sent of a strain, but at a locus where it can no longer hide all that was left possible: what was proven there was of another strain. */
    void take(Genome strain, Map<Locus, List<Allele>> known)
    {
        var fits = new EnumMap<Locus, List<Allele>>(Locus.class);
        known.forEach((locus, left) ->
        {
            var still = hideable(strain, locus).stream().filter(left::contains).toList();
            if (!still.isEmpty() && still.size() == left.size())
                fits.put(locus, still);
        });
        if (fits.isEmpty())
            narrowed.remove(strain);
        else
            narrowed.put(strain, fits);
    }

    /**
     * Rules out what others' grafts did too, then reads all their grafts again together, since what one proves may settle another's. Where two leave
     * nothing between them, as an addon's going may do, what the first said stands.
     */
    static GeneClues together(Collection<GeneClues> each)
    {
        var all = new GeneClues();
        each.forEach(all::join);
        all.settle(new LinkedHashSet<>());
        return all;
    }

    private void join(GeneClues other)
    {
        // Every one is kept, however many they are between them
        for (var graft : other.grafts)
            if (!grafts.contains(graft))
                grafts.addLast(graft);
        for (var strain : other.strains())
        {
            var both = new EnumMap<Locus, List<Allele>>(Locus.class);
            both.putAll(narrowed(strain));
            other.narrowed(strain).forEach((locus, left) ->
            {
                var fits = may(strain, locus).stream().filter(left::contains).toList();
                if (!fits.isEmpty())
                    both.put(locus, fits);
            });
            take(strain, both);
        }
    }

    boolean kept(Graft graft)
    {
        return grafts.contains(graft);
    }

    /** Keeps grafts already read, as saved or sent, the oldest going past the most kept. */
    void takeGrafts(Collection<Graft> read)
    {
        for (var graft : read)
            if (!grafts.contains(graft))
                grafts.addLast(graft);
        while (grafts.size() > MOST_GRAFTS)
            grafts.removeFirst();
    }

    void clear()
    {
        narrowed.clear();
        grafts.clear();
    }
}
