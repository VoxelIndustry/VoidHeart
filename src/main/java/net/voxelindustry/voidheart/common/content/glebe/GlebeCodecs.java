package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** How genomes and saved glebes are written, kept apart from the pure rules. */
public final class GlebeCodecs
{
    public static final Codec<Allele> ALLELE = Codec.STRING.comapFlatMap(name ->
    {
        try
        {
            return DataResult.success(Allele.valueOf(name.toUpperCase(Locale.ROOT)));
        }
        catch (IllegalArgumentException unknown)
        {
            return DataResult.error(() -> "Unknown allele " + name);
        }
    }, allele -> allele.name().toLowerCase(Locale.ROOT));

    public static final Codec<Genome> GENOME = RecordCodecBuilder.<List<List<Allele>>>create(instance -> instance.group(
                    ALLELE.listOf().fieldOf("first").forGetter(sets -> sets.get(0)),
                    ALLELE.listOf().fieldOf("second").forGetter(sets -> sets.get(1)))
            .apply(instance, List::of))
            .comapFlatMap(GlebeCodecs::genome, genome -> List.of(List.of(genome.first()), List.of(genome.second())));

    private static DataResult<Genome> genome(List<List<Allele>> sets)
    {
        try
        {
            return DataResult.success(new Genome(sets.get(0).toArray(Allele[]::new), sets.get(1).toArray(Allele[]::new)));
        }
        catch (IllegalArgumentException malformed)
        {
            return DataResult.error(malformed::getMessage);
        }
    }

    static final Codec<Glebe.SavedLineage> LINEAGE = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Glebe.SavedLineage::id),
            Codec.INT.fieldOf("reach").forGetter(Glebe.SavedLineage::reach)
    ).apply(instance, Glebe.SavedLineage::new));

    static final Codec<Glebe.SavedPlanting> PLANTING = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Glebe.SavedPlanting::id),
            Codec.INT.fieldOf("lineage").forGetter(Glebe.SavedPlanting::lineage),
            GENOME.fieldOf("genome").forGetter(Glebe.SavedPlanting::genome)
    ).apply(instance, Glebe.SavedPlanting::new));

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
