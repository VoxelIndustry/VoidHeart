package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.HeadSeed;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.random.RandomGenerator;

/** What a bud cut before it opens leaves: a seed with a rare gene its garden's strains lack, two of them once its head has lifted, three in its last minute. Pure. */
public final class BudSeed
{
    private BudSeed()
    {
    }

    /** How many rare genes a bud so far grown leaves. */
    static int genes(int grown)
    {
        return grown >= BudPosture.GROWS - BudPosture.FACES ? 3 : grown >= BudPosture.GROWS / 2 ? 2 : 1;
    }

    static Genome of(int grown, List<Genome> garden, RandomGenerator random)
    {
        var rare = new ArrayList<>(Arrays.stream(HeadSeed.values()).map(seed -> seed.gene).toList());
        // The ones it lacks first, each part in any order, so that a garden with every one still gets some
        for (int i = rare.size() - 1; i > 0; i--)
            java.util.Collections.swap(rare, i, random.nextInt(i + 1));
        rare.sort(java.util.Comparator.comparing(gene -> garden.stream().anyMatch(strain -> carries(strain, gene))));
        var given = EnumSet.noneOf(Locus.class);
        Genome seed = null;
        for (var gene : rare)
        {
            if (given.size() == genes(grown))
                break;
            if (!given.add(gene.locus))
                continue;
            seed = seed == null ? WildStock.seed(gene, random) : seed.with(gene.locus, gene, true).with(gene.locus, gene, false);
        }
        return seed;
    }

    private static boolean carries(Genome strain, Allele gene)
    {
        return strain.first()[gene.locus.ordinal()] == gene || strain.second()[gene.locus.ordinal()] == gene;
    }
}
