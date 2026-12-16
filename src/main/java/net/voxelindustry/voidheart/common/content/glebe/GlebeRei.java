package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.page;

/**
 * The Glebe's numbers, which a scion's lore keeps to words, written out on REI pages, and the genes each wild growth gives the sickle. Only loaded when REI
 * is present.
 */
public final class GlebeRei
{
    private GlebeRei()
    {
    }

    public static void registerDisplays()
    {
        page(GlebeContent.SCION, "first_furrow",
                line("glebe.clock", GlebeBalance.STEP_TICKS / 20, GlebeBalance.GROWN_STEPS, GlebeBalance.RIPE_STEPS),
                line("glebe.reach", GlebeBalance.FULL_REACH, GlebeBalance.LIGHT_WEIGHT, number(GlebeBalance.HALVING_WEIGHT), GlebeBalance.LEAST_REACH),
                line("glebe.feeds", LevelGlebeGround.LIGHT_FEED, LevelGlebeGround.DARK_FEED, LevelGlebeGround.WATER_REACH, GlebeBalance.CARRION_REACH,
                        GlebeBalance.CARRION_TICKS / 20),
                line("glebe.spread", GlebeBalance.SPORE_RADIUS, GlebeBalance.RHIZOME_RADIUS, Math.round(GlebeBalance.CONTEST_ODDS * 100)),
                line("glebe.sports", number(GlebeBalance.DRIFT_SPORT_ODDS * 100), number(GlebeBalance.WILD_SPORT_ODDS * 100), GlebeBalance.SPORT_RIPE_CELLS),
                line("glebe.genes", GlebeBalance.SESSILE_CELLS, GlebeBalance.SESSILE_HOLD, Math.round(GlebeBalance.RHIZOME_REGROW_ODDS * 100),
                        GlebeBalance.SYMBIONT_HOLD, Math.round(GlebeBalance.PARASITE_ODDS * 100)));

        var cuts = new ArrayList<Component>();
        cuts.add(line("glebe.weeds"));
        for (var source : WildStock.Source.values())
        {
            if (source == WildStock.Source.WEED)
                continue;
            var genes = Component.empty();
            boolean first = true;
            for (var allele : source.signature().values())
            {
                if (!first)
                    genes.append(", ");
                genes.append(Component.translatable(MODID + ".glebe.allele." + allele.name().toLowerCase(Locale.ROOT)));
                first = false;
            }
            var name = Component.translatable(MODID + ".rei.glebe.source." + source.name().toLowerCase(Locale.ROOT));
            if (source.rare)
                cuts.add(line("glebe.rare_cut", name));
            else if (source.carriedRarely != null)
                cuts.add(line("glebe.place_cut", name, genes, allele(source.carriedRarely), Math.round(GlebeBalance.PLACE_CARRY_ODDS * 100)));
            else
                cuts.add(line("glebe.cut", name, genes));
        }
        cuts.add(line("glebe.head_seeds", Math.round(GlebeBalance.HEAD_SEED_ODDS * 100)));
        page(GlebeContent.SICKLE, "first_furrow", cuts.toArray(Component[]::new));

        page(GlebeContent.GRAFTING_BENCH, "grafting", line("glebe.graft", GlebeBalance.GRAFT_TICKS / 20, GlebeBalance.GRAFT_OFFERING, GlebeBalance.GRAFT_TANK),
                line("glebe.graft_mutagen"));
        page(GlebeContent.TRELLIS, "first_furrow", line("glebe.trellis", GlebeBalance.TRELLIS_REACH));

        // Each mutagen's push, and how often it misses on a heavy child
        var miss = line("glebe.mutagen_miss", number(GlebeBalance.MUTAGEN_MISS_PER_WEIGHT * 100), GlebeBalance.LIGHT_WEIGHT,
                number(GlebeBalance.MUTAGEN_MISS_MOST * 100));
        for (var push : GlebeMutagens.pushes().entrySet())
            page(push.getKey(), "sport", line("glebe.mutagen", Component.translatable(locus(push.getValue().locus)), allele(push.getValue())), miss);
        page(net.voxelindustry.voidheart.common.content.creation.CreationContent.STRAND_OF_CREATION, "sport", line("glebe.mutagen_strand"));
        page(GlebeContent.ROGATION_ASH, "sport", line("glebe.rogation_ash"));
        page(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.PERENNIAL_SEED, "perennial", line("glebe.perennial_cut"),
                line("glebe.perennial_grow",
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.SMALL) / 1200,
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.MEDIUM) / 1200,
                        net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.perennialTicks(net.voxelindustry.voidheart.common.content.abomination.FrameSize.LARGE) / 1200),
                line("glebe.perennial_feed"), line("glebe.perennial_open"));
    }

    private static String locus(Locus locus)
    {
        return MODID + ".glebe.locus." + locus.name().toLowerCase(Locale.ROOT);
    }

    private static Component allele(Allele allele)
    {
        return Component.translatable(MODID + ".glebe.allele." + allele.name().toLowerCase(Locale.ROOT));
    }

    private static String number(double value)
    {
        return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.valueOf(value);
    }
}
