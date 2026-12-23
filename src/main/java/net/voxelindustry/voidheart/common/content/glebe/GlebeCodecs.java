package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** How genomes and saved glebes are written, kept apart from the pure rules. */
public final class GlebeCodecs
{
    /** A genome as its alleles' names in lower case, the mod's own bare and an addon's by its whole id. */
    public static final Codec<Genome> GENOME = RecordCodecBuilder.<List<List<String>>>create(instance -> instance.group(
                    Codec.STRING.listOf().fieldOf("first").forGetter(sets -> sets.get(0)),
                    Codec.STRING.listOf().fieldOf("second").forGetter(sets -> sets.get(1)))
            .apply(instance, List::of))
            .comapFlatMap(GlebeCodecs::genome, genome -> List.of(names(genome.first()), names(genome.second())));

    private static List<String> names(Allele[] alleles)
    {
        return Arrays.stream(alleles).map(allele -> allele.name().toLowerCase(Locale.ROOT)).toList();
    }

    private static DataResult<Genome> genome(List<List<String>> sets)
    {
        try
        {
            return DataResult.success(new Genome(alleles(sets.get(0)), alleles(sets.get(1))));
        }
        catch (IllegalArgumentException malformed)
        {
            return DataResult.error(malformed::getMessage);
        }
    }

    /**
     * A gene of an addon since taken out reads as the plain one at its locus, so the strain, and the whole glebe saved with it, outlives the addon.
     */
    private static Allele[] alleles(List<String> names)
    {
        var alleles = new Allele[names.size()];
        for (int i = 0; i < alleles.length; i++)
        {
            var name = names.get(i);
            var allele = Allele.byName(name);
            if (allele == null && name.contains(":") && i < Locus.values().length)
                allele = Allele.of(Locus.values()[i]).getFirst();
            if (allele == null)
                throw new IllegalArgumentException("Unknown allele " + name);
            alleles[i] = allele;
        }
        return alleles;
    }

    static final Codec<Glebe.SavedLineage> LINEAGE = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Glebe.SavedLineage::id),
            Codec.INT.fieldOf("reach").forGetter(Glebe.SavedLineage::reach)
    ).apply(instance, Glebe.SavedLineage::new));

    /** Pressures by name, one no longer known passed over. */
    private static final Codec<List<Pressure>> SHAPED = Codec.STRING.listOf().xmap(
            names -> names.stream().map(Pressure::byId).filter(java.util.Objects::nonNull).toList(),
            shaped -> shaped.stream().map(Pressure::id).toList());

    static final Codec<Glebe.SavedPlanting> PLANTING = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Glebe.SavedPlanting::id),
            Codec.INT.fieldOf("lineage").forGetter(Glebe.SavedPlanting::lineage),
            GENOME.fieldOf("genome").forGetter(Glebe.SavedPlanting::genome),
            SHAPED.optionalFieldOf("shaped", List.of()).forGetter(Glebe.SavedPlanting::shaped),
            Codec.LONG.optionalFieldOf("origin", Glebe.NOWHERE).forGetter(Glebe.SavedPlanting::origin)
    ).apply(instance, Glebe.SavedPlanting::new));

    static final Codec<TrunkLarder> LARDER = RecordCodecBuilder.create(instance -> instance.group(
            GENOME.fieldOf("from").forGetter(TrunkLarder::from),
            Codec.INT.optionalFieldOf("held", 0).forGetter(TrunkLarder::held),
            Codec.INT.optionalFieldOf("bottles", 0).forGetter(TrunkLarder::bottles)
    ).apply(instance, TrunkLarder::new));

    static final Codec<Glebe.Hedge> HEDGE = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("position").forGetter(Glebe.Hedge::position),
            GENOME.fieldOf("genome").forGetter(Glebe.Hedge::genome),
            Codec.INT.fieldOf("mother").forGetter(Glebe.Hedge::mother),
            Codec.INT.fieldOf("father").forGetter(Glebe.Hedge::father)
    ).apply(instance, Glebe.Hedge::new));

    /** Cells as three flat lists, so a large glebe saves as arrays rather than one compound per cell. */
    static final Codec<List<Glebe.SavedCell>> CELLS = RecordCodecBuilder.<List<Glebe.SavedCell>>create(instance -> instance.group(
            Codec.LONG_STREAM.xmap(stream -> stream.boxed().toList(), list -> list.stream().mapToLong(Long::longValue))
                    .fieldOf("positions").forGetter(cells -> cells.stream().map(Glebe.SavedCell::position).toList()),
            Codec.INT_STREAM.xmap(stream -> stream.boxed().toList(), list -> list.stream().mapToInt(Integer::intValue))
                    .fieldOf("plantings").forGetter(cells -> cells.stream().map(Glebe.SavedCell::planting).toList()),
            Codec.INT_STREAM.xmap(stream -> stream.boxed().toList(), list -> list.stream().mapToInt(Integer::intValue))
                    .fieldOf("ages").forGetter(cells -> cells.stream().map(Glebe.SavedCell::age).toList())
    ).apply(instance, GlebeCodecs::cells));

    private static List<Glebe.SavedCell> cells(List<Long> positions, List<Integer> plantings, List<Integer> ages)
    {
        int count = Math.min(positions.size(), Math.min(plantings.size(), ages.size()));
        var cells = new ArrayList<Glebe.SavedCell>(count);
        for (int i = 0; i < count; i++)
            cells.add(new Glebe.SavedCell(positions.get(i), plantings.get(i), ages.get(i)));
        return cells;
    }

    private GlebeCodecs()
    {
    }
}
