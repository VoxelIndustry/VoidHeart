package net.voxelindustry.voidheart.client.screen;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** How the Herbal and the Grafting Bench put strains and genes into words. */
final class HerbalWords
{
    private HerbalWords()
    {
    }

    static Component gene(Allele gene)
    {
        return Component.translatable(gene.nameKey());
    }

    static Component locus(Locus locus)
    {
        return Component.translatable(GraftingBenchScreen.locusKey(locus));
    }

    /** What a strain is called, or its habit and what feeds it for one without a name. */
    static Component strain(Genome strain)
    {
        var name = ClientHerbal.nameOf(strain);
        return name != null ? Component.literal(name) : kind(strain);
    }

    static Component kind(Genome strain)
    {
        return Component.translatable(MODID + ".herbal.kind", gene(strain.expressed(Locus.FEED)), gene(strain.expressed(Locus.HABIT)));
    }

    /** What sets a strain apart past its habit and feed: its yield and temper, or its spread for one with neither. */
    static Component marks(Genome strain)
    {
        var marks = new ArrayList<Component>();
        if (strain.expressed(Locus.YIELD) != Allele.NOTHING)
            marks.add(gene(strain.expressed(Locus.YIELD)));
        if (strain.expressed(Locus.TEMPER) != Allele.INERT)
            marks.add(gene(strain.expressed(Locus.TEMPER)));
        if (marks.isEmpty())
            marks.add(gene(strain.expressed(Locus.SPREAD)));
        return listed(marks);
    }

    static MutableComponent listed(Collection<? extends Component> parts)
    {
        var line = Component.empty();
        boolean first = true;
        for (var part : parts)
        {
            if (!first)
                line.append(", ");
            line.append(part);
            first = false;
        }
        return line;
    }

    /** Where something came from, the strains it came from aside. */
    static Component origin(Origin origin)
    {
        var where = MODID + ".herbal.from." + origin.where().name().toLowerCase(Locale.ROOT);
        if (origin.source() == null)
            return Component.translatable(where);
        return Component.translatable(where, Component.translatable(MODID + ".rei.glebe.source." + origin.source().name().toLowerCase(Locale.ROOT)));
    }

    /** Where to look for a gene not met yet. An addon's says so under its own namespace, or nothing does. */
    static Component hint(Allele gene)
    {
        var key = gene.id().getNamespace() + ".glebe.hint." + gene.id().getPath();
        return Component.translatable(Language.getInstance().has(key) ? key : MODID + ".glebe.hint.unknown");
    }

    /** What is known of the gene a strain hides behind the one it shows, or null where nothing is but that it may. */
    static @Nullable Component hidden(Genome strain, Locus locus)
    {
        var hidden = ClientHerbal.get().hidden(strain, locus, ClientHerbal.seesHidden());
        if (hidden.gene() == strain.expressed(locus))
            return Component.translatable(MODID + ".herbal.true");
        if (hidden.gene() != null)
            return Component.translatable(MODID + ".herbal.hides", gene(hidden.gene()));
        if (hidden.sure())
            return Component.translatable(MODID + ".herbal.hides_one", known(hidden));
        if (hidden.may().size() < Allele.bred(locus).stream().filter(gene -> strain.expressed(locus).dominantOver(gene)).count())
            return Component.translatable(MODID + ".herbal.may_hide", known(hidden));
        return null;
    }

    /** The genes a strain may hide, those not met yet left unnamed. */
    private static Component known(Herbal.Hidden hidden)
    {
        var met = ClientHerbal.get().met();
        List<Component> names = new ArrayList<>();
        boolean unmet = false;
        for (var gene : hidden.may())
        {
            if (met.containsKey(gene))
                names.add(gene(gene));
            else
                unmet = true;
        }
        if (unmet)
            names.add(Component.translatable(MODID + ".herbal.unmet_one"));
        return listed(names);
    }

    /** Runs lines into one component, as a tooltip takes them. */
    static List<Component> lines(@Nullable Component... lines)
    {
        var kept = new ArrayList<Component>();
        for (var line : lines)
            if (line != null)
                kept.add(line);
        return kept;
    }
}
