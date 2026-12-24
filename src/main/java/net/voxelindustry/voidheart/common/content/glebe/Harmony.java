package net.voxelindustry.voidheart.common.content.glebe;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Genes that together make a strain do something none of them does alone. Each asks for a gene at two places or more; where any of several does at one of
 * them, what it does goes by which one the strain shows, and each such pairing is a {@link Chord} of its own. A gardener finds one as a strain of theirs
 * first ripens with it. Pure, and unit tested.
 */
public enum Harmony
{
    /** Monsters that see its light come to it. */
    FALSE_LANTERN(any(Allele.GLOW), any(Allele.HUNGRY)),
    /** Monsters in its light grow drowsy. */
    VESPER_LAMP(any(Allele.GLOW), any(Allele.SOPORIFIC)),
    /** What it bears gathers in its trunk. */
    LARDER_TRUNK(any(Allele.CANOPY), any(Allele.FRUIT, Allele.SAP)),
    /** Its sap runs back to where it was planted. */
    TAPROOT(any(Allele.RHIZOME), any(Allele.SAP)),
    /** Its clump raises one bloom, which pours for all of it. */
    GREAT_BLOOM(any(Allele.SESSILE), any(Allele.ESSENCE)),
    /** Its temper drifts past its edge. */
    ILL_WIND(any(Allele.SPORE), any(Allele.SNARING, Allele.THORNED, Allele.SOPORIFIC, Allele.HUNGRY)),

    /** Its clump raises one great head. */
    GREAT_HEAD(any(Allele.SESSILE), any(Allele.ARMED)),
    /** How its heads strike goes by its habit. */
    THISTLE(any(Allele.ARMED), any(Allele.CARPET, Allele.CREEPER, Allele.STALK, Allele.ROOT, Allele.CANOPY)),
    /** What its heads' strikes do goes by its temper. */
    BARB(any(Allele.ARMED), any(Allele.INERT, Allele.SNARING, Allele.SOPORIFIC, Allele.THORNED, Allele.NOURISHING, Allele.HUNGRY)),
    /** Which essence it pours goes by its feed. */
    DISTILLATE(any(Allele.ESSENCE), any(Allele.LIGHT, Allele.WATER, Allele.DARK, Allele.LEY, Allele.VOID, Allele.SEEP, Allele.CARRION, Allele.BLOOD)),
    /** Its fruit is thrown, and does as its temper does. */
    WINDFALL(any(Allele.FRUIT), any(Allele.SNARING, Allele.SOPORIFIC, Allele.THORNED, Allele.HUNGRY)),
    /** Its fruit steadies whoever eats it. */
    PHYSIC(any(Allele.FRUIT), any(Allele.NOURISHING)),
    /** Its fruit draws some of the void's hold out of whoever eats it. */
    BEZOAR(any(Allele.FRUIT), any(Allele.NOURISHING), any(Allele.SEEP)),
    /** Its sap keeps its temper, for the oils brewed from it and for what a hungry or a nourishing one does as it is. */
    TINCTURE(any(Allele.SAP), any(Allele.SNARING, Allele.SOPORIFIC, Allele.THORNED, Allele.NOURISHING, Allele.HUNGRY)),
    /** Its puffs carry its temper. */
    MIASMA(any(Allele.SPORES), any(Allele.SNARING, Allele.SOPORIFIC, Allele.THORNED, Allele.NOURISHING, Allele.HUNGRY)),
    /** It takes ground back from a breach's flesh. */
    RECLAIMER(any(Allele.OVERGROWS), any(Allele.SEEP));

    /**
     * One pairing of a harmony.
     *
     * @param by the gene its harmony goes by, or null for one done one way alone
     */
    public record Chord(Harmony harmony, @Nullable Allele by)
    {
        /** What it is saved as and told by. */
        public String id()
        {
            return harmony.id() + (by == null ? "" : "." + by.name().toLowerCase(Locale.ROOT));
        }

        /** What it does, in a line. */
        public String lineKey()
        {
            return MODID + ".glebe.harmony." + id() + ".line";
        }

        /** Every gene that makes it, one for each place it asks for. */
        public List<Allele> genes()
        {
            return harmony.places.stream().map(any -> any.size() == 1 ? any.getFirst() : by).toList();
        }

        /** A strain made of nothing but its genes and the plainest others, to draw it by. */
        public Genome strain()
        {
            var strain = WildStock.PLAIN;
            for (var gene : genes())
                strain = strain.with(gene.locus, gene, true).with(gene.locus, gene, false);
            return strain;
        }

        /** The chord saved under an id, or null for one no longer known. */
        public static @Nullable Chord byId(String id)
        {
            for (var harmony : values())
                for (var chord : harmony.chords)
                    if (chord.id().equals(id))
                        return chord;
            return null;
        }
    }

    /** The genes that do at each place it asks for, at most one of which leaves a choice. */
    private final List<List<Allele>> places;
    private final List<Chord>        chords;

    @SafeVarargs
    Harmony(List<Allele>... places)
    {
        this.places = List.of(places);
        var choice = Arrays.stream(places).filter(any -> any.size() > 1).findFirst();
        chords = choice.isPresent() ? choice.get().stream().map(gene -> new Chord(this, gene)).toList() : List.of(new Chord(this, null));
    }

    private static List<Allele> any(Allele... genes)
    {
        return List.of(genes);
    }

    public String id()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public String nameKey()
    {
        return MODID + ".glebe.harmony." + id();
    }

    /** What the Herbal hints of it before it is found. */
    public String hintKey()
    {
        return MODID + ".glebe.harmony." + id() + ".hint";
    }

    /** The genes that do at each place it asks for: one, but at the place it goes by. */
    public List<List<Allele>> places()
    {
        return places;
    }

    /** Its pairings, one for each gene it goes by. */
    public List<Chord> chords()
    {
        return chords;
    }

    /** The pairing of it a strain shows, or null for a strain that lacks one of its genes. */
    public @Nullable Chord in(Genome strain)
    {
        for (var any : places)
            if (!any.contains(strain.expressed(any.getFirst().locus)))
                return null;
        for (var chord : chords)
            if (chord.by == null || strain.expressed(chord.by.locus) == chord.by)
                return chord;
        return null;
    }

    /** Every pairing of every harmony, in order. */
    public static List<Chord> chordsOfAll()
    {
        return Arrays.stream(values()).flatMap(harmony -> harmony.chords.stream()).toList();
    }

    /** Every harmony a strain shows, those it does most with first. */
    public static List<Chord> of(Genome strain)
    {
        var shown = new ArrayList<Chord>();
        for (var harmony : values())
        {
            var chord = harmony.in(strain);
            if (chord != null)
                shown.add(chord);
        }
        return shown;
    }
}
