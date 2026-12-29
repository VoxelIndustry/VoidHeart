package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.StrainNames.Given;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * What one gardener's Herbal holds, written by what they do: every strain they have grown and where it came from, every gene they have met and where,
 * what their grafts prove of the genes strains hide, the harmonies their strains ripened with, the bowers that stood round their Trellises, the names
 * they gave, and what turned up in it that they never wrote. A client holds a copy of its own player's, kept up by {@link Page}s. Pure, and unit tested.
 */
public final class Herbal
{
    /** The most strains kept. Past it, the oldest without a name of its gardener's goes. */
    static final int MOST_GROWN  = 512;
    /** The most scions not yet planted whose origin is remembered, the oldest forgotten first. */
    static final int MOST_LOOSE  = 256;
    /** The most strains anything proven is kept of, beside those grown. */
    static final int MOST_PROVEN = 512;

    /**
     * What a copy of the Herbal has yet to hear of.
     *
     * @param whole  whether it is all there is, a copy starting over from it
     * @param gone   the strains no longer kept, to be taken out before those grown are put in
     * @param grafts the grafts behind what is proven, which may prove more beside a mate's
     */
    public record Page(boolean whole, List<Genome> gone, Map<Genome, Origin> grown, Map<Allele, Origin> met, Map<Genome, Map<Locus, List<Allele>>> proven,
                       List<GeneClues.Graft> grafts, List<Harmony.Chord> found, List<Bower> bowers, Map<Genome, MarginNote> margins)
    {
    }

    /** What a Herbal is saved as. */
    record Saved(Map<Genome, Origin> grown, Map<Genome, Origin> loose, Map<Allele, Origin> met, Map<Genome, Map<Locus, List<Allele>>> proven,
                 List<GeneClues.Graft> grafts, Map<Genome, Given> named, List<Harmony.Chord> found, List<Bower> bowers, Map<Genome, MarginNote> margins)
    {
    }

    /**
     * What a gardener knows of the gene a strain hides at a locus.
     *
     * @param gene the gene it hides, the one it shows again if it breeds true, or null while that isn't known
     * @param may  every gene it may still hide
     * @param sure whether it is known to hide some gene other than the one it shows
     */
    public record Hidden(@Nullable Allele gene, List<Allele> may, boolean sure)
    {
    }

    private final LinkedHashMap<Genome, Origin> grown = new LinkedHashMap<>();
    private final LinkedHashMap<Genome, Origin> loose = new LinkedHashMap<>();
    private final LinkedHashMap<Allele, Origin> met   = new LinkedHashMap<>();
    private final LinkedHashMap<Genome, Given>  named = new LinkedHashMap<>();
    private final GeneClues                     clues;

    private final LinkedHashSet<Harmony.Chord>  found = new LinkedHashSet<>();
    private final LinkedHashSet<Bower>          bowers = new LinkedHashSet<>();
    /** What was written by a strain that its gardener never wrote. */
    private final LinkedHashMap<Genome, MarginNote> margins = new LinkedHashMap<>();

    private final Set<Genome> newlyGone   = new LinkedHashSet<>();
    private final Set<Genome> newlyGrown  = new LinkedHashSet<>();
    private final Set<Allele> newlyMet    = new LinkedHashSet<>();
    private final Set<Genome> newlyProven = new LinkedHashSet<>();
    private final Set<GeneClues.Graft> newlyBred = new LinkedHashSet<>();
    private final Set<Harmony.Chord> newlyFound = new LinkedHashSet<>();
    private final Set<Bower> newlyRaised = new LinkedHashSet<>();
    private final Set<Genome> newlyNoted = new LinkedHashSet<>();

    public Herbal()
    {
        this(new GeneClues());
    }

    private Herbal(GeneClues clues)
    {
        this.clues = clues;
    }

    static Herbal restore(Saved saved)
    {
        var herbal = new Herbal();
        herbal.grown.putAll(saved.grown());
        herbal.loose.putAll(saved.loose());
        herbal.met.putAll(saved.met());
        saved.proven().forEach(herbal.clues::take);
        herbal.clues.takeGrafts(saved.grafts());
        herbal.named.putAll(saved.named());
        herbal.found.addAll(saved.found());
        herbal.bowers.addAll(saved.bowers());
        herbal.margins.putAll(saved.margins());
        return herbal;
    }

    Saved save()
    {
        return new Saved(grown, loose, met, proven(clues.strains()), clues.grafts(), named, List.copyOf(found), List.copyOf(bowers), margins);
    }

    private Map<Genome, Map<Locus, List<Allele>>> proven(Collection<Genome> strains)
    {
        var proven = new LinkedHashMap<Genome, Map<Locus, List<Allele>>>();
        for (var strain : strains)
            proven.put(strain, clues.narrowed(strain));
        return proven;
    }

    // Writing

    /** Writes a scion cut from somewhere. */
    public void cut(Genome strain, Origin origin, boolean seesHidden)
    {
        meet(strain, origin, seesHidden);
        remember(strain, origin);
    }

    /**
     * Writes a graft, with what it proves.
     *
     * @param forced the gene a mutagen forced on the child, or null where none did
     */
    public void graft(Genome mother, Genome father, Genome child, @Nullable Allele forced, boolean seesHidden)
    {
        meet(mother, Origin.UNKNOWN, seesHidden);
        meet(father, Origin.UNKNOWN, seesHidden);
        if (forced != null)
            meet(forced, Origin.MUTAGEN);
        bred(Origin.graft(mother, father), mother, father, child, forced == null ? null : forced.locus, seesHidden);
    }

    /** Writes a hedge cross cut from between two strains, which proves as much of them as a graft. */
    public void hedge(Genome mother, Genome father, Genome child, boolean seesHidden)
    {
        bred(Origin.hedge(mother, father), mother, father, child, null, seesHidden);
    }

    private void bred(Origin origin, Genome mother, Genome father, Genome child, @Nullable Locus forced, boolean seesHidden)
    {
        meet(child, origin, seesHidden);
        remember(child, origin);
        var graft = new GeneClues.Graft(mother, father, child, forced);
        if (!clues.kept(graft))
            newlyBred.add(graft);
        newlyProven.addAll(clues.read(graft));
        // Told of with nothing proven, so copies forget them too
        newlyProven.addAll(clues.trim(MOST_PROVEN, grown::containsKey));
    }

    /** Writes a strain planted, false if it was grown before. */
    public boolean grow(Genome strain, boolean seesHidden)
    {
        if (grown.containsKey(strain))
            return false;
        var origin = loose.remove(strain);
        if (origin == null)
            origin = Origin.UNKNOWN;
        meet(strain, origin, seesHidden);
        if (grown.size() >= MOST_GROWN)
        {
            for (var strains = grown.keySet().iterator(); strains.hasNext(); )
            {
                var oldest = strains.next();
                if (called(oldest))
                    continue;
                strains.remove();
                margins.remove(oldest);
                newlyGone.add(oldest);
                break;
            }
        }
        grown.put(strain, origin);
        newlyGrown.add(strain);
        return true;
    }

    /** Whether its gardener gave the strain a name and hasn't taken it back. */
    private boolean called(Genome strain)
    {
        var given = named.get(strain);
        return given != null && !given.name().isBlank();
    }

    /** Writes that a strain ripened, and gives back the harmonies it shows that were never found before. */
    public List<Harmony.Chord> ripen(Genome strain)
    {
        var fresh = Harmony.of(strain).stream().filter(found::add).toList();
        newlyFound.addAll(fresh);
        return fresh;
    }

    /** Writes that bowers stood round a Trellis, and gives back those that never did before. */
    public List<Bower> raise(Collection<Bower> stood)
    {
        var fresh = stood.stream().filter(bowers::add).toList();
        newlyRaised.addAll(fresh);
        return fresh;
    }

    /**
     * Has a note turn up by one of a garden's strains, false with nothing left to say. One that gives a hidden gene away proves it as a graft would.
     *
     * @param garden the strains of the garden its gardener planted
     */
    public boolean annotate(Collection<Genome> garden, boolean seesHidden, RandomGenerator random)
    {
        var written = MarginNote.next(this, garden, seesHidden, random);
        if (written == null)
            return false;
        margins.put(written.strain(), written.note());
        newlyNoted.add(written.strain());
        var gene = written.note().gene();
        if (gene != null)
        {
            var known = new HashMap<>(clues.narrowed(written.strain()));
            known.put(gene.locus, List.of(gene));
            clues.take(written.strain(), known);
            newlyProven.add(written.strain());
        }
        return true;
    }

    /** Meets every gene the strains grown hide, for whoever has come to see them. */
    public void seeHidden()
    {
        grown.forEach((strain, origin) -> meet(strain, origin, true));
    }

    private void remember(Genome strain, Origin origin)
    {
        if (grown.containsKey(strain) || loose.containsKey(strain))
            return;
        if (loose.size() >= MOST_LOOSE)
            loose.remove(loose.keySet().iterator().next());
        loose.put(strain, origin);
    }

    /** Meets every gene a strain shows, and those it hides for whoever sees them, but one breeding never gives only once it shows. */
    private void meet(Genome strain, Origin origin, boolean seesHidden)
    {
        for (var locus : Locus.values())
        {
            meet(strain.expressed(locus), origin);
            if (seesHidden && strain.hidden(locus).bred)
                meet(strain.hidden(locus), origin);
        }
    }

    private void meet(Allele gene, Origin origin)
    {
        if (met.putIfAbsent(gene, origin.place()) == null)
            newlyMet.add(gene);
    }

    /** Names a strain, or takes its name back given a blank one. */
    public void name(Genome strain, String name, long at)
    {
        // Names are ordered by when they were last given, so the newest shows wherever they are listed
        named.remove(strain);
        named.put(strain, new Given(StrainNames.clean(name), at));
    }

    /** Takes over names others gave, as when a covenant parts and each side keeps what everything was called. */
    void keep(Map<Genome, Given> names)
    {
        var together = StrainNames.together(List.of(named, names));
        named.clear();
        named.putAll(together);
    }

    // Reading

    /** Every strain grown, the first first, and where each came from. */
    public Map<Genome, Origin> grown()
    {
        return Collections.unmodifiableMap(grown);
    }

    /** Every gene met, and where. */
    public Map<Allele, Origin> met()
    {
        return Collections.unmodifiableMap(met);
    }

    /** Every gene of a locus there is to know of: those breeding gives, and any other that was met or that a strain grown bears or hides. */
    public List<Allele> genes(Locus locus)
    {
        return Allele.of(locus).stream().filter(gene -> gene.bred || met.containsKey(gene)
                || grown.keySet().stream().anyMatch(strain -> strain.hidden(locus) == gene)).toList();
    }

    /** Every harmony a strain of theirs ripened with, the first found first. */
    public Set<Harmony.Chord> found()
    {
        return Collections.unmodifiableSet(found);
    }

    /** Every bower that stood round a Trellis of theirs, the first raised first. */
    public Set<Bower> bowers()
    {
        return Collections.unmodifiableSet(bowers);
    }

    /** What was written by strains of theirs that they never wrote. */
    public Map<Genome, MarginNote> margins()
    {
        return Collections.unmodifiableMap(margins);
    }

    /** The names this gardener gave, and those they kept from a covenant they left. */
    public Map<Genome, Given> named()
    {
        return Collections.unmodifiableMap(named);
    }

    /** What is known of the gene a strain hides at a locus, everything to whoever studied The Hidden Seed. */
    public Hidden hidden(Genome strain, Locus locus, boolean seesHidden)
    {
        var shown = strain.expressed(locus);
        if (seesHidden)
            return new Hidden(strain.hidden(locus), List.of(strain.hidden(locus)), strain.hidden(locus) != shown);
        var may = clues.may(strain, locus);
        return new Hidden(may.size() == 1 ? may.getFirst() : null, may, !may.contains(shown));
    }

    /**
     * A gardener's Herbal read together with their mates': every strain and gene any of them wrote, what all their grafts prove between them, and the
     * harmonies any found and bowers any raised. Where two wrote the same, it is told as its reader wrote it. Their own strains come after their mates', as
     * the last grown. Names are kept apart, by {@link StrainNames}.
     */
    public static Herbal together(Herbal own, Collection<Herbal> mates)
    {
        var all = new Herbal(GeneClues.together(Stream.concat(Stream.of(own), mates.stream()).map(herbal -> herbal.clues).toList()));
        for (var mate : mates)
            mate.grown.forEach(all.grown::putIfAbsent);
        own.grown.forEach(all.grown::putLast);
        all.met.putAll(own.met);
        all.found.addAll(own.found);
        all.bowers.addAll(own.bowers);
        all.margins.putAll(own.margins);
        for (var mate : mates)
        {
            mate.met.forEach(all.met::putIfAbsent);
            all.found.addAll(mate.found);
            all.bowers.addAll(mate.bowers);
            mate.margins.forEach(all.margins::putIfAbsent);
        }
        return all;
    }

    // Copies

    /** Everything in it, for a copy starting over. */
    public Page whole()
    {
        return new Page(true, List.of(), new LinkedHashMap<>(grown), new LinkedHashMap<>(met), proven(clues.strains()), clues.grafts(), List.copyOf(found),
                List.copyOf(bowers), new LinkedHashMap<>(margins));
    }

    /** What was written since this was last asked, or null for nothing. */
    @Nullable Page news()
    {
        if (newlyGone.isEmpty() && newlyGrown.isEmpty() && newlyMet.isEmpty() && newlyProven.isEmpty() && newlyBred.isEmpty() && newlyFound.isEmpty() && newlyRaised.isEmpty()
            && newlyNoted.isEmpty())
            return null;
        var strains = new LinkedHashMap<Genome, Origin>();
        for (var strain : newlyGrown)
            if (grown.containsKey(strain))
                strains.put(strain, grown.get(strain));
        var genes = new LinkedHashMap<Allele, Origin>();
        for (var gene : newlyMet)
            genes.put(gene, met.get(gene));
        var notes = new LinkedHashMap<Genome, MarginNote>();
        for (var strain : newlyNoted)
            if (margins.containsKey(strain))
                notes.put(strain, margins.get(strain));
        var page = new Page(false, List.copyOf(newlyGone), strains, genes, proven(newlyProven), List.copyOf(newlyBred), List.copyOf(newlyFound),
                List.copyOf(newlyRaised), notes);
        newlyGone.clear();
        newlyGrown.clear();
        newlyMet.clear();
        newlyProven.clear();
        newlyBred.clear();
        newlyFound.clear();
        newlyRaised.clear();
        newlyNoted.clear();
        return page;
    }

    /** Copies in what a page tells. */
    public void read(Page page)
    {
        if (page.whole())
        {
            grown.clear();
            met.clear();
            found.clear();
            bowers.clear();
            margins.clear();
            clues.clear();
        }
        page.gone().forEach(grown::remove);
        page.gone().forEach(margins::remove);
        margins.putAll(page.margins());
        grown.putAll(page.grown());
        met.putAll(page.met());
        found.addAll(page.found());
        bowers.addAll(page.bowers());
        page.proven().forEach(clues::take);
        clues.takeGrafts(page.grafts());
    }
}
