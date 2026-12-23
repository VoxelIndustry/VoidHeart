package net.voxelindustry.voidheart.common.content.glebe;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * What a place asks of the glebe growing on it, which the sports thrown there lean toward: a feed met there other than the strain's own, a rival at its
 * border, feet crossing it, things left lying or dying on it, a wall to climb, or a blade that keeps cutting it. Each asks for one gene, or for a second once
 * a strain shows the first.
 */
public enum Pressure
{
    WATER(Allele.WATER),
    DARK(Allele.DARK),
    LEY(Allele.LEY),
    VOID(Allele.VOID),
    SEEP(Allele.SEEP),
    CARRION(Allele.CARRION),
    BLOOD(Allele.BLOOD),
    /** A cell of another lineage beside it. */
    RIVAL(Allele.HOLDS, Allele.OVERGROWS),
    /** Creatures walking through it. */
    TREAD(Allele.SNARING, Allele.THORNED),
    /** Creatures dying on it, or things left lying there. */
    LITTER(Allele.HUNGRY),
    /** A wall beside it or an overhang over it. */
    WALL(Allele.CREEPER),
    /** Ripe cells cut away there more than once. */
    BLADE(Allele.RHIZOME);

    public final Locus        locus;
    public final List<Allele> genes;

    Pressure(Allele... genes)
    {
        this.genes = List.of(genes);
        this.locus = genes[0].locus;
    }

    /** The feed whose being met is the pressure, or null for one that is no feed. */
    public @Nullable Allele feed()
    {
        return locus == Locus.FEED ? genes.getFirst() : null;
    }

    /** The gene it asks of a strain next, or null when the strain shows all it could ask for. */
    public @Nullable Allele asks(Genome strain)
    {
        int shown = genes.indexOf(strain.expressed(locus));
        return shown + 1 < genes.size() ? genes.get(shown + 1) : null;
    }

    /** What it is called in a line, as in "shaped by the water near it". */
    public String nameKey()
    {
        return "voidheart.glebe.pressure." + id();
    }

    public String id()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable Pressure byId(String id)
    {
        for (var pressure : values())
        {
            if (pressure.id().equals(id))
                return pressure;
        }
        return null;
    }
}
