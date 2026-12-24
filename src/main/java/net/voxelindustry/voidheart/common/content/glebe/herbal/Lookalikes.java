package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells apart strains that would read the same in a list. Some differ in steadiness alone, which is only worth saying of those. The rest show the same
 * genes throughout and differ in what they hide, so they are numbered in the order they were first grown, which no later one changes.
 */
public final class Lookalikes
{
    public static final Lookalikes NONE = new Lookalikes();

    private static final Set<Locus> BUT_STEADINESS = EnumSet.complementOf(EnumSet.of(Locus.STEADINESS));

    private final Map<Genome, Integer>           places     = new HashMap<>();
    private final Map<List<Allele>, Set<Allele>> steadiness = new HashMap<>();

    private Lookalikes()
    {
    }

    /** @param grown every strain grown, the first first */
    public static Lookalikes of(Collection<Genome> grown)
    {
        var told = new Lookalikes();
        var alike = new HashMap<List<Allele>, Integer>();
        for (var strain : grown)
        {
            told.places.put(strain, alike.merge(shown(strain, EnumSet.allOf(Locus.class)), 1, Integer::sum));
            told.steadiness.computeIfAbsent(shown(strain, BUT_STEADINESS), look -> new HashSet<>()).add(strain.expressed(Locus.STEADINESS));
        }
        return told;
    }

    /** Which of the strains showing the same genes this is, from 1, or 1 for one never grown. */
    public int place(Genome strain)
    {
        return places.getOrDefault(strain, 1);
    }

    /** Whether another strain is told from this one by its steadiness alone. */
    public boolean bySteadiness(Genome strain)
    {
        return steadiness.getOrDefault(shown(strain, BUT_STEADINESS), Set.of()).size() > 1;
    }

    private static List<Allele> shown(Genome strain, Set<Locus> loci)
    {
        var shown = new ArrayList<Allele>();
        for (var locus : loci)
            shown.add(strain.expressed(locus));
        return shown;
    }
}
