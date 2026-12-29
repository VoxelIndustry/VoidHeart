package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A line by a strain in a Herbal that its gardener never wrote, once their garden has two lineages showing Teeming. A strain gets one at most, and what it
 * says is always so.
 *
 * @param gene the gene it gives away, for {@link Line#HIDES} alone
 */
public record MarginNote(Line line, @Nullable Allele gene)
{
    public enum Line
    {
        /** By a strain showing Teeming, in this order, each once. */
        ALL_OF_US, A_THIRD, PLENTY,
        /** By one hiding it. */
        FOLDED,
        /** By any other, giving away a gene it hides that its gardener doesn't know of. */
        HIDES,
        /** By one with nothing to give away, in this order, each once. */
        ROOTS, READ, NO_RELATION;

        public String key()
        {
            return MODID + ".herbal.margin." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final List<Line> OWN = List.of(Line.ALL_OF_US, Line.A_THIRD, Line.PLENTY), SPARE = List.of(Line.ROOTS, Line.READ, Line.NO_RELATION);

    /** A note and the strain it is written by. */
    record Written(Genome strain, MarginNote note)
    {
    }

    /**
     * What is written next in a Herbal by one of a garden's strains, or null with nothing left to say. The first is always by one showing Teeming, which
     * tells who writes.
     *
     * @param garden the strains of the garden its gardener planted
     */
    static @Nullable Written next(Herbal herbal, Collection<Genome> garden, boolean seesHidden, RandomGenerator random)
    {
        var bare = new ArrayList<>(garden.stream().filter(strain -> herbal.grown().containsKey(strain) && !herbal.margins().containsKey(strain)).distinct().toList());
        if (herbal.margins().isEmpty())
            bare.removeIf(strain -> !shows(strain));
        while (!bare.isEmpty())
        {
            var strain = bare.remove(random.nextInt(bare.size()));
            var note = by(herbal, strain, seesHidden, random);
            if (note != null)
                return new Written(strain, note);
        }
        return null;
    }

    private static @Nullable MarginNote by(Herbal herbal, Genome strain, boolean seesHidden, RandomGenerator random)
    {
        if (shows(strain))
            return unsaid(herbal, OWN);
        if (strain.hidden(Allele.TEEMING.locus) == Allele.TEEMING)
            return new MarginNote(Line.FOLDED, null);
        var kept = Arrays.stream(Locus.values()).map(strain::hidden)
                .filter(gene -> gene.bred && gene != strain.expressed(gene.locus) && herbal.hidden(strain, gene.locus, seesHidden).gene() == null).toList();
        return kept.isEmpty() ? unsaid(herbal, SPARE) : new MarginNote(Line.HIDES, kept.get(random.nextInt(kept.size())));
    }

    private static boolean shows(Genome strain)
    {
        return strain.expressed(Allele.TEEMING.locus) == Allele.TEEMING;
    }

    private static @Nullable MarginNote unsaid(Herbal herbal, List<Line> lines)
    {
        return lines.stream().filter(line -> herbal.margins().values().stream().noneMatch(note -> note.line == line)).findFirst()
                .map(line -> new MarginNote(line, null)).orElse(null);
    }
}
