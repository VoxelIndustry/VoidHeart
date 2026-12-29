package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** How the Herbal and the Grafting Bench put strains and genes into words, and mark what is known of them. */
final class HerbalWords
{
    static final int STUD     = 5;
    /** From a gene's name to the stud after it. */
    static final int STUD_GAP = 4;

    private HerbalWords()
    {
    }

    static Component gene(Allele gene)
    {
        return Component.translatable(ClientHerbal.named(gene) ? gene.nameKey() : MODID + ".herbal.unnamed");
    }

    /** What was written by a strain that its gardener never wrote, or null for nothing. */
    static @Nullable Component margin(Genome strain)
    {
        var note = ClientHerbal.get().margins().get(strain);
        if (note == null)
            return null;
        return note.gene() == null ? VoidVoice.line(note.line().key()) : VoidVoice.line(note.line().key(), gene(note.gene()));
    }

    static Component locus(Locus locus)
    {
        return Component.translatable(GraftingBenchScreen.locusKey(locus));
    }

    /** What a strain is called, or its habit and what feeds it for one without a name, numbered if another grown before it shows the same genes. */
    static Component strain(Genome strain)
    {
        var name = ClientHerbal.nameOf(strain);
        if (name != null)
            return Component.literal(name);
        int place = ClientHerbal.lookalikes().place(strain);
        return place == 1 ? kind(strain) : Component.translatable(MODID + ".herbal.lookalike", kind(strain), numeral(place));
    }

    /** Roman as far as vanilla names its levels. */
    private static Component numeral(int number)
    {
        var key = "enchantment.level." + number;
        return Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(String.valueOf(number));
    }

    static Component kind(Genome strain)
    {
        return Component.translatable(MODID + ".herbal.kind", gene(strain.expressed(Locus.FEED)), gene(strain.expressed(Locus.HABIT)));
    }

    /**
     * What sets a strain apart past its habit and feed: its yield and temper, then how it spreads and meets rivals where that isn't as most do, and its
     * steadiness where nothing else tells it from another.
     */
    static Component marks(Genome strain)
    {
        var marks = new ArrayList<Component>();
        if (strain.expressed(Locus.YIELD) != Allele.NOTHING)
            marks.add(gene(strain.expressed(Locus.YIELD)));
        if (strain.expressed(Locus.TEMPER) != Allele.INERT)
            marks.add(gene(strain.expressed(Locus.TEMPER)));
        if (marks.isEmpty() || strain.expressed(Locus.SPREAD) != Allele.RUNNER)
            marks.add(gene(strain.expressed(Locus.SPREAD)));
        if (strain.expressed(Locus.RIVALRY) != Allele.YIELDS)
            marks.add(gene(strain.expressed(Locus.RIVALRY)));
        if (ClientHerbal.lookalikes().bySteadiness(strain))
            marks.add(gene(strain.expressed(Locus.STEADINESS)));
        return listed(marks);
    }

    /** The lilac stud after a gene proven to hide nothing else, {@link #STUD} wide. */
    static void stud(GuiGraphicsExtractor graphics, int x, int y)
    {
        for (int row = 0; row < STUD; row++)
        {
            int in = Math.abs(row - STUD / 2);
            graphics.fill(x + in, y + 1 + row, x + STUD - in, y + 2 + row, ResearchScreen.KNOWN_COLOR);
        }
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
        if (origin.shaped() != null)
            return Component.translatable(where + ".shaped", Component.translatable(origin.shaped().nameKey()));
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
        if (hidden.gene() != null && !ClientHerbal.named(hidden.gene()))
            return Component.translatable(MODID + ".herbal.hides_unnamed");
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

    /** The leaves and the stalks a bower is made of. */
    static Component storeys(Bower bower)
    {
        return Component.translatable(MODID + ".herbal.bower.storeys", gene(bower.temper), gene(bower.yield));
    }

    /** The genes a harmony asks for, and where any of several does, the place they stand at. */
    static Component asks(Harmony harmony)
    {
        return joined(harmony.places().stream().map(HerbalWords::either).toList());
    }

    private static Component either(List<Allele> any)
    {
        if (any.size() == 1)
            return gene(any.getFirst());
        if (any.size() == 2)
            return Component.translatable(MODID + ".herbal.harmony.either", gene(any.getFirst()), gene(any.getLast()));
        var locus = any.getFirst().locus;
        boolean whole = Allele.of(locus).stream().filter(gene -> gene.kind() != null).allMatch(any::contains);
        return Component.translatable(MODID + ".herbal.harmony.goes_by" + (whole ? "" : "_some"), locus(locus));
    }

    /** The genes one pairing of a harmony is made of. */
    static Component genes(Harmony.Chord chord)
    {
        return joined(chord.genes().stream().map(HerbalWords::gene).toList());
    }

    private static Component joined(List<Component> genes)
    {
        return ComponentUtils.formatList(genes, Component.literal(" + "));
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
