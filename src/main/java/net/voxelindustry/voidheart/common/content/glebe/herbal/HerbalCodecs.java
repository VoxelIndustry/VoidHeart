package net.voxelindustry.voidheart.common.content.glebe.herbal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Alleles;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Pressure;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin.Where;
import net.voxelindustry.voidheart.common.content.glebe.herbal.StrainNames.Given;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** How Herbals are saved and sent, kept apart from what they hold. */
public final class HerbalCodecs
{
    // Saved: genes by name, as genomes are, one no longer registered passed over

    private static final Codec<Optional<Allele>> GENE = Codec.STRING.xmap(name -> Optional.ofNullable(Allele.byName(name)),
            gene -> gene.map(allele -> allele.name().toLowerCase(Locale.ROOT)).orElse(""));

    private static final Codec<Origin> ORIGIN = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.xmap(name -> named(Where.values(), name).orElse(Where.SCION), HerbalCodecs::name).fieldOf("where").forGetter(Origin::where),
            GlebeCodecs.GENOME.optionalFieldOf("mother").forGetter(origin -> Optional.ofNullable(origin.mother())),
            GlebeCodecs.GENOME.optionalFieldOf("father").forGetter(origin -> Optional.ofNullable(origin.father())),
            Codec.STRING.optionalFieldOf("source").forGetter(origin -> Optional.ofNullable(origin.source()).map(HerbalCodecs::name)),
            Codec.STRING.optionalFieldOf("shaped").forGetter(origin -> Optional.ofNullable(origin.shaped()).map(HerbalCodecs::name))
    ).apply(instance, (where, mother, father, source, shaped) -> new Origin(where, mother.orElse(null), father.orElse(null),
            source.flatMap(name -> named(WildStock.Source.values(), name)).orElse(null), shaped.flatMap(name -> named(Pressure.values(), name)).orElse(null))));

    private static final Codec<GeneClues.Graft> GRAFT = RecordCodecBuilder.create(instance -> instance.group(
            GlebeCodecs.GENOME.fieldOf("mother").forGetter(GeneClues.Graft::mother),
            GlebeCodecs.GENOME.fieldOf("father").forGetter(GeneClues.Graft::father),
            GlebeCodecs.GENOME.fieldOf("child").forGetter(GeneClues.Graft::child),
            Codec.STRING.optionalFieldOf("forced").forGetter(graft -> Optional.ofNullable(graft.forced()).map(HerbalCodecs::name))
    ).apply(instance, (mother, father, child, forced) -> new GeneClues.Graft(mother, father, child,
            forced.flatMap(name -> named(Locus.values(), name)).orElse(null))));

    private static final Codec<Given> GIVEN = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(Given::name),
            Codec.LONG.fieldOf("at").forGetter(Given::at)
    ).apply(instance, Given::new));

    /** What a strain may hide by locus. Where one of its genes is no longer registered the rest prove nothing, as the strain itself reads otherwise there. */
    private static final Codec<Map<Locus, List<Allele>>> PROVEN = Codec.unboundedMap(Codec.STRING, GENE.listOf()).xmap(saved ->
    {
        var proven = new LinkedHashMap<Locus, List<Allele>>();
        saved.forEach((name, genes) ->
        {
            if (genes.stream().allMatch(Optional::isPresent))
                named(Locus.values(), name).ifPresent(locus -> proven.put(locus, genes.stream().map(Optional::get).toList()));
        });
        return proven;
    }, proven ->
    {
        var saved = new LinkedHashMap<String, List<Optional<Allele>>>();
        proven.forEach((locus, genes) -> saved.put(name(locus), genes.stream().map(Optional::of).toList()));
        return saved;
    });

    /** Harmonies by name, one no longer known passed over. */
    private static final Codec<List<Harmony.Chord>> FOUND = Codec.STRING.listOf().xmap(
            names -> names.stream().map(Harmony.Chord::byId).filter(Objects::nonNull).toList(),
            found -> found.stream().map(Harmony.Chord::id).toList());

    /** Bowers by name, as harmonies are. */
    private static final Codec<List<Bower>> RAISED = Codec.STRING.listOf().xmap(
            names -> names.stream().map(Bower::byId).filter(Objects::nonNull).toList(),
            raised -> raised.stream().map(Bower::id).toList());

    /** Notes by the strain they are written by, one whose line or gene is no longer known passed over. */
    private static final Codec<Map<Genome, MarginNote>> MARGINS = keyed(GlebeCodecs.GENOME.xmap(Optional::of, Optional::get), "strain",
            RecordCodecBuilder.<Optional<MarginNote>>create(instance -> instance.group(
                    Codec.STRING.fieldOf("line").forGetter(note -> note.map(said -> name(said.line())).orElse("")),
                    Codec.STRING.optionalFieldOf("gene").forGetter(note -> note.map(MarginNote::gene).map(gene -> gene.name().toLowerCase(Locale.ROOT)))
            ).apply(instance, (line, gene) -> named(MarginNote.Line.values(), line)
                    .filter(said -> gene.isEmpty() ? said != MarginNote.Line.HIDES : Allele.byName(gene.get()) != null)
                    .map(said -> new MarginNote(said, gene.map(Allele::byName).orElse(null))))), "note").xmap(saved ->
    {
        var margins = new LinkedHashMap<Genome, MarginNote>();
        saved.forEach((strain, note) -> note.ifPresent(said -> margins.put(strain, said)));
        return margins;
    }, margins ->
    {
        var saved = new LinkedHashMap<Genome, Optional<MarginNote>>();
        margins.forEach((strain, note) -> saved.put(strain, Optional.of(note)));
        return saved;
    });

    static final Codec<Herbal> HERBAL = RecordCodecBuilder.<Herbal.Saved>create(instance -> instance.group(
            keyed(GlebeCodecs.GENOME.xmap(Optional::of, Optional::get), "strain", ORIGIN, "origin").optionalFieldOf("grown", Map.of()).forGetter(Herbal.Saved::grown),
            keyed(GlebeCodecs.GENOME.xmap(Optional::of, Optional::get), "strain", ORIGIN, "origin").optionalFieldOf("loose", Map.of()).forGetter(Herbal.Saved::loose),
            keyed(GENE, "gene", ORIGIN, "origin").optionalFieldOf("met", Map.of()).forGetter(Herbal.Saved::met),
            keyed(GlebeCodecs.GENOME.xmap(Optional::of, Optional::get), "strain", PROVEN, "may").optionalFieldOf("proven", Map.of()).forGetter(Herbal.Saved::proven),
            GRAFT.listOf().optionalFieldOf("grafts", List.of()).forGetter(Herbal.Saved::grafts),
            keyed(GlebeCodecs.GENOME.xmap(Optional::of, Optional::get), "strain", GIVEN, "given").optionalFieldOf("named", Map.of()).forGetter(Herbal.Saved::named),
            FOUND.optionalFieldOf("found", List.of()).forGetter(Herbal.Saved::found),
            RAISED.optionalFieldOf("bowers", List.of()).forGetter(Herbal.Saved::bowers),
            MARGINS.optionalFieldOf("margins", Map.of()).forGetter(Herbal.Saved::margins)
    ).apply(instance, Herbal.Saved::new)).xmap(Herbal::restore, Herbal::save);

    /** A map as a list of pairs in its own order, since genomes can't be keys of a compound. */
    private static <K, V> Codec<Map<K, V>> keyed(Codec<Optional<K>> key, String keyName, Codec<V> value, String valueName)
    {
        Codec<Map.Entry<Optional<K>, V>> entry = RecordCodecBuilder.create(instance -> instance.group(
                key.fieldOf(keyName).forGetter(Map.Entry::getKey),
                value.fieldOf(valueName).forGetter(Map.Entry::getValue)
        ).apply(instance, Map::entry));
        return entry.listOf().xmap(entries ->
        {
            var map = new LinkedHashMap<K, V>();
            entries.forEach(pair -> pair.getKey().ifPresent(held -> map.put(held, pair.getValue())));
            return map;
        }, map ->
        {
            var entries = new ArrayList<Map.Entry<Optional<K>, V>>(map.size());
            map.forEach((held, with) -> entries.add(Map.entry(Optional.of(held), with)));
            return entries;
        });
    }

    private static String name(Enum<?> constant)
    {
        return constant.name().toLowerCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> Optional<E> named(E[] constants, String name)
    {
        for (var constant : constants)
            if (constant.name().equalsIgnoreCase(name))
                return Optional.of(constant);
        return Optional.empty();
    }

    // Sent: genes by their ids in the synced registry

    private static final StreamCodec<ByteBuf, Allele> GENE_SENT = ByteBufCodecs.VAR_INT.map(id ->
    {
        var gene = Alleles.byRawId(id);
        if (gene == null)
            throw new IllegalArgumentException("No Glebe gene has the id " + id);
        return gene;
    }, Alleles::rawId);

    public static final StreamCodec<ByteBuf, Genome> STRAIN_SENT = StreamCodec.of((buffer, strain) ->
    {
        for (var locus : Locus.values())
        {
            GENE_SENT.encode(buffer, strain.expressed(locus));
            GENE_SENT.encode(buffer, strain.hidden(locus));
        }
    }, buffer ->
    {
        var first = new Allele[Locus.values().length];
        var second = new Allele[first.length];
        for (int i = 0; i < first.length; i++)
        {
            first[i] = GENE_SENT.decode(buffer);
            second[i] = GENE_SENT.decode(buffer);
        }
        return new Genome(first, second);
    });

    private static final StreamCodec<ByteBuf, Origin> ORIGIN_SENT = StreamCodec.composite(
            constant(Where.values()), Origin::where,
            ByteBufCodecs.optional(STRAIN_SENT), origin -> Optional.ofNullable(origin.mother()),
            ByteBufCodecs.optional(STRAIN_SENT), origin -> Optional.ofNullable(origin.father()),
            ByteBufCodecs.optional(constant(WildStock.Source.values())), origin -> Optional.ofNullable(origin.source()),
            ByteBufCodecs.optional(constant(Pressure.values())), origin -> Optional.ofNullable(origin.shaped()),
            (where, mother, father, source, shaped) -> new Origin(where, mother.orElse(null), father.orElse(null), source.orElse(null), shaped.orElse(null)));

    private static final StreamCodec<ByteBuf, GeneClues.Graft> GRAFT_SENT = StreamCodec.composite(
            STRAIN_SENT, GeneClues.Graft::mother,
            STRAIN_SENT, GeneClues.Graft::father,
            STRAIN_SENT, GeneClues.Graft::child,
            ByteBufCodecs.optional(constant(Locus.values())), graft -> Optional.ofNullable(graft.forced()),
            (mother, father, child, forced) -> new GeneClues.Graft(mother, father, child, forced.orElse(null)));

    private static final StreamCodec<ByteBuf, Harmony.Chord> CHORD_SENT = constant(Harmony.chordsOfAll());

    private static final StreamCodec<ByteBuf, MarginNote> MARGIN_SENT = StreamCodec.composite(
            constant(MarginNote.Line.values()), MarginNote::line,
            ByteBufCodecs.optional(GENE_SENT), note -> Optional.ofNullable(note.gene()),
            (line, gene) -> new MarginNote(line, gene.orElse(null)));

    static final StreamCodec<ByteBuf, Herbal.Page> PAGE = StreamCodec.composite(
            ByteBufCodecs.BOOL, Herbal.Page::whole,
            STRAIN_SENT.apply(ByteBufCodecs.list()), Herbal.Page::gone,
            map(STRAIN_SENT, ORIGIN_SENT), Herbal.Page::grown,
            map(GENE_SENT, ORIGIN_SENT), Herbal.Page::met,
            map(STRAIN_SENT, map(constant(Locus.values()), GENE_SENT.apply(ByteBufCodecs.list()))), Herbal.Page::proven,
            GRAFT_SENT.apply(ByteBufCodecs.list()), Herbal.Page::grafts,
            CHORD_SENT.apply(ByteBufCodecs.list()), Herbal.Page::found,
            constant(Bower.values()).apply(ByteBufCodecs.list()), Herbal.Page::bowers,
            map(STRAIN_SENT, MARGIN_SENT), Herbal.Page::margins,
            Herbal.Page::new);

    static final StreamCodec<ByteBuf, Map<Genome, String>> NAMES = map(STRAIN_SENT, ByteBufCodecs.stringUtf8(StrainNames.LONGEST * 4));

    private static <K, V> StreamCodec<ByteBuf, Map<K, V>> map(StreamCodec<ByteBuf, K> key, StreamCodec<ByteBuf, V> value)
    {
        return ByteBufCodecs.map(LinkedHashMap::new, key, value);
    }

    private static <E> StreamCodec<ByteBuf, E> constant(E[] constants)
    {
        return constant(List.of(constants));
    }

    private static <E> StreamCodec<ByteBuf, E> constant(List<E> constants)
    {
        Function<Integer, E> byId = id -> constants.get(Math.floorMod(id, constants.size()));
        return ByteBufCodecs.VAR_INT.map(byId, constants::indexOf);
    }

    private HerbalCodecs()
    {
    }
}
