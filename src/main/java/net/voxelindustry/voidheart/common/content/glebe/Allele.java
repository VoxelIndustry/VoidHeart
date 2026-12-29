package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * An allele a strain can carry. Within a locus, an allele listed earlier is dominant over one listed later, so the plain alleles show and the rich ones
 * hide until two parents both carry them. An allele's weight counts against its strain's vigour only while it is expressed.
 * <p>
 * The mod's own stand as the constants here, each backed by a {@link BuiltInAllele} that code tells apart through {@link #kind()}. An addon's, a temper or a
 * yield, has no kind, acts through its {@link #brought()} and comes last in its locus, so it hides behind every one of the mod's own. There is one instance
 * per allele, so they compare with {@code ==}, and each is also in the game's registry, see {@link Alleles}.
 */
public final class Allele
{
    private static final List<Allele>             ALL      = new ArrayList<>();
    private static final Map<String, Allele>      BY_NAME  = new ConcurrentHashMap<>();
    private static final Map<Locus, List<Allele>> BY_LOCUS = new EnumMap<>(Locus.class);
    private static final Map<Locus, List<Allele>> BRED     = new EnumMap<>(Locus.class);

    static
    {
        for (var locus : Locus.values())
        {
            BY_LOCUS.put(locus, new ArrayList<>());
            BRED.put(locus, new ArrayList<>());
        }
    }

    public static final Allele CARPET     = builtIn(BuiltInAllele.CARPET);
    public static final Allele CREEPER    = builtIn(BuiltInAllele.CREEPER);
    public static final Allele STALK      = builtIn(BuiltInAllele.STALK);
    public static final Allele ROOT       = builtIn(BuiltInAllele.ROOT);
    public static final Allele CANOPY     = builtIn(BuiltInAllele.CANOPY);

    public static final Allele RUNNER     = builtIn(BuiltInAllele.RUNNER);
    public static final Allele SESSILE    = builtIn(BuiltInAllele.SESSILE);
    public static final Allele BUD        = builtIn(BuiltInAllele.BUD);
    public static final Allele RHIZOME    = builtIn(BuiltInAllele.RHIZOME);
    public static final Allele SPORE      = builtIn(BuiltInAllele.SPORE);

    public static final Allele LIGHT      = builtIn(BuiltInAllele.LIGHT);
    public static final Allele WATER      = builtIn(BuiltInAllele.WATER);
    public static final Allele DARK       = builtIn(BuiltInAllele.DARK);
    public static final Allele LEY        = builtIn(BuiltInAllele.LEY);
    public static final Allele VOID       = builtIn(BuiltInAllele.VOID);
    public static final Allele SEEP       = builtIn(BuiltInAllele.SEEP);
    public static final Allele CARRION    = builtIn(BuiltInAllele.CARRION);
    public static final Allele BLOOD      = builtIn(BuiltInAllele.BLOOD);

    public static final Allele NOTHING    = builtIn(BuiltInAllele.NOTHING);
    public static final Allele GLOW       = builtIn(BuiltInAllele.GLOW);
    public static final Allele FRUIT      = builtIn(BuiltInAllele.FRUIT);
    public static final Allele SAP        = builtIn(BuiltInAllele.SAP);
    public static final Allele ESSENCE    = builtIn(BuiltInAllele.ESSENCE);
    public static final Allele SHADE      = builtIn(BuiltInAllele.SHADE);
    public static final Allele SPORES     = builtIn(BuiltInAllele.SPORES);
    public static final Allele ARMED      = builtIn(BuiltInAllele.ARMED);

    public static final Allele INERT      = builtIn(BuiltInAllele.INERT);
    public static final Allele SNARING    = builtIn(BuiltInAllele.SNARING);
    public static final Allele SOPORIFIC  = builtIn(BuiltInAllele.SOPORIFIC);
    public static final Allele THORNED    = builtIn(BuiltInAllele.THORNED);
    public static final Allele NOURISHING = builtIn(BuiltInAllele.NOURISHING);
    public static final Allele HUNGRY     = builtIn(BuiltInAllele.HUNGRY);

    public static final Allele YIELDS     = builtIn(BuiltInAllele.YIELDS);
    public static final Allele HOLDS      = builtIn(BuiltInAllele.HOLDS);
    public static final Allele SYMBIONT   = builtIn(BuiltInAllele.SYMBIONT);
    public static final Allele OVERGROWS  = builtIn(BuiltInAllele.OVERGROWS);
    public static final Allele PARASITIC  = builtIn(BuiltInAllele.PARASITIC);
    public static final Allele DEVOURS    = builtIn(BuiltInAllele.DEVOURS);

    public static final Allele DRIFTING   = builtIn(BuiltInAllele.DRIFTING);
    public static final Allele WILD       = builtIn(BuiltInAllele.WILD);
    public static final Allele FIXED      = builtIn(BuiltInAllele.FIXED);
    public static final Allele BARREN     = builtIn(BuiltInAllele.BARREN);
    public static final Allele TEEMING    = builtIn(BuiltInAllele.TEEMING);

    public final Locus   locus;
    public final int     weight;
    /** How hard a rivalry allele presses into another strain's cells. */
    public final int     attack;
    /** How hard a rivalry allele holds its own cells. */
    public final int     defence;
    /** Whether crossing, sports and common mutagens can ever give it; a breach's flesh, a garden's Teeming and Barren come no such way. */
    public final boolean bred;

    private final Identifier              id;
    private final @Nullable BuiltInAllele kind;
    private final @Nullable AddonGene     brought;
    private final int                     index;

    private Allele(Identifier id, @Nullable BuiltInAllele kind, @Nullable AddonGene brought, Locus locus, int weight, int attack, int defence, boolean bred,
                   int index)
    {
        this.id = id;
        this.kind = kind;
        this.brought = brought;
        this.locus = locus;
        this.weight = weight;
        this.attack = attack;
        this.defence = defence;
        this.bred = bred;
        this.index = index;
    }

    private static Allele builtIn(BuiltInAllele kind)
    {
        var allele = new Allele(Identifier.fromNamespaceAndPath(MODID, kind.name().toLowerCase(Locale.ROOT)), kind, null, kind.locus, kind.weight, kind.attack,
                kind.defence, kind.bred, ALL.size());
        add(allele);
        return allele;
    }

    /** Makes an allele of an addon's. Only {@link Alleles} calls it, which also puts it in the game's registry. */
    static synchronized Allele create(Identifier id, Locus locus, int weight, AddonGene brought)
    {
        if (BY_NAME.containsKey(id.toString()))
            throw new IllegalArgumentException("A Glebe gene " + id + " is already registered");
        var allele = unlisted(id, locus, weight, brought, ALL.size());
        add(allele);
        return allele;
    }

    /** Makes an addon's allele without listing it, for tests that must not leave it behind for others. */
    static Allele unlisted(Identifier id, Locus locus, int weight, AddonGene brought, int index)
    {
        if (id.getNamespace().equals(MODID))
            throw new IllegalArgumentException("An addon's gene " + id + " can't be in the mod's own namespace");
        return new Allele(id, null, brought, locus, weight, 0, 0, true, index);
    }

    private static void add(Allele allele)
    {
        ALL.add(allele);
        BY_NAME.put(allele.name(), allele);
        BY_LOCUS.get(allele.locus).add(allele);
        if (allele.bred)
            BRED.get(allele.locus).add(allele);
    }

    /** Whether this allele shows over the other when both sit at one locus. */
    public boolean dominantOver(Allele other)
    {
        return index <= other.index;
    }

    /** Every allele, the mod's own first in their order, then addons' in the order they were registered. */
    public static List<Allele> all()
    {
        return Collections.unmodifiableList(ALL);
    }

    public static List<Allele> of(Locus locus)
    {
        return BY_LOCUS.get(locus);
    }

    /** The alleles of a locus that breeding can give. */
    public static List<Allele> bred(Locus locus)
    {
        return BRED.get(locus);
    }

    /** The allele of that {@link #name()}, whatever its case, or null for one nothing registered, as an addon's since taken out. */
    public static @Nullable Allele byName(String name)
    {
        return BY_NAME.get(name.contains(":") ? name.toLowerCase(Locale.ROOT) : name.toUpperCase(Locale.ROOT));
    }

    /** Its constant's name for the mod's own, as {@code LEY}, or an addon's whole id. Saved in lower case. */
    public String name()
    {
        return kind != null ? kind.name() : id.toString();
    }

    public Identifier id()
    {
        return id;
    }

    /** The mod's own allele this is, or null for an addon's. */
    public @Nullable BuiltInAllele kind()
    {
        return kind;
    }

    /** What an addon's allele waits on, is forced by and does, or null for the mod's own. */
    public @Nullable AddonGene brought()
    {
        return brought;
    }

    /** Where it stands among {@link #all()}, the same for the mod's own on every side. */
    public int index()
    {
        return index;
    }

    /** {@code <namespace>.glebe.allele.<path>}, its name. */
    public String nameKey()
    {
        return id.getNamespace() + ".glebe.allele." + id.getPath();
    }

    /** {@code <namespace>.glebe.trait.<path>}, what it does, as a scion's tooltip says it. */
    public String traitKey()
    {
        return id.getNamespace() + ".glebe.trait." + id.getPath();
    }

    @Override
    public String toString()
    {
        return name();
    }
}
