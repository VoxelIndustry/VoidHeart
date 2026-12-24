package net.voxelindustry.voidheart.common.content.glebe;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The strains cut from wild growth. A void-touched weed gives plain ones: carpets with few alleles, light enough to spread wide and quick. Its first allele
 * at each locus is always a plain one it shows; its second may be a rarer one it only carries, such as another habit or a rhizome, which crossing two
 * carriers brings out. One come up in a pylon's field feeds on void energy besides, pure. The dungeons' flora give their own signature genes pure, shown and carried, over a weed's at every other locus, and the Daedalus's
 * Writhing Growth hides any allele breeding can give in its carried slot. A far place's growth gives its own signature the same way, and like the
 * Snare Root now and then carries one more gene hidden. A head mob's seed carries one rare gene pure.
 */
public final class WildStock
{
    static final Map<Locus, List<Allele>> POOLS = new EnumMap<>(Map.of(
            Locus.HABIT, List.of(Allele.CARPET),
            Locus.SPREAD, List.of(Allele.RUNNER, Allele.BUD),
            Locus.FEED, List.of(Allele.LIGHT, Allele.LEY, Allele.WATER, Allele.DARK),
            Locus.YIELD, List.of(Allele.NOTHING, Allele.GLOW, Allele.FRUIT),
            Locus.TEMPER, List.of(Allele.INERT, Allele.SNARING),
            Locus.RIVALRY, List.of(Allele.YIELDS, Allele.HOLDS),
            Locus.STEADINESS, List.of(Allele.DRIFTING, Allele.FIXED)));

    /** What a weed may carry hidden at each locus, beside what it shows; habits and spreads repeat the plain ones so the rare stay rare. */
    static final Map<Locus, List<Allele>> CARRIED = new EnumMap<>(Map.of(
            Locus.HABIT, List.of(Allele.CARPET, Allele.CARPET, Allele.CARPET, Allele.CARPET, Allele.CREEPER, Allele.STALK, Allele.ROOT),
            Locus.SPREAD, List.of(Allele.RUNNER, Allele.BUD, Allele.RUNNER, Allele.BUD, Allele.RHIZOME),
            Locus.FEED, List.of(Allele.LIGHT, Allele.LEY, Allele.WATER, Allele.DARK),
            Locus.YIELD, List.of(Allele.NOTHING, Allele.GLOW, Allele.FRUIT),
            Locus.TEMPER, List.of(Allele.INERT, Allele.SNARING),
            Locus.RIVALRY, List.of(Allele.YIELDS, Allele.HOLDS),
            Locus.STEADINESS, List.of(Allele.DRIFTING, Allele.FIXED)));

    /** The strain a scion holds when nothing says otherwise. */
    public static final Genome PLAIN = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);

    private WildStock()
    {
    }

    /** Wild growth a sickle cuts a scion from, and the genes each gives pure. */
    public enum Source
    {
        WEED(false),
        /** A weed come up in a pylon's field. */
        CHARGED_WEED(false, Allele.VOID),
        SNARE_ROOT(Allele.ARMED, Allele.ROOT, Allele.SNARING),
        EMBER_MYCELIUM(false, Allele.SPORE, Allele.CARRION),
        SPORE_PUFFBALL(false, Allele.SPORE, Allele.SPORES),
        STILL_KELP(false, Allele.STALK, Allele.WATER),
        DRIFT_ALGAE(false, Allele.CREEPER, Allele.WATER),
        STILL_ANEMONE(false, Allele.WATER, Allele.THORNED),
        TUBE_WORMS(false, Allele.STALK, Allele.SEEP),
        GLOW_ALGAE(false, Allele.WATER, Allele.GLOW),
        LUMEN_CORAL(false, Allele.STALK, Allele.GLOW, Allele.HOLDS),
        WRITHING_GROWTH(true),
        INTAKE_ALGAE(Allele.SYMBIONT, Allele.WATER, Allele.RHIZOME),
        DUST_MOSS(Allele.SHADE, Allele.DARK, Allele.SESSILE),
        VERDIGRIS(Allele.ESSENCE, Allele.CREEPER, Allele.LEY),
        HORN_LICHEN(Allele.SOPORIFIC, Allele.DARK, Allele.SPORE),
        WELL_FERN(Allele.SAP, Allele.STALK, Allele.LIGHT),
        CONDENSATE_MOSS(Allele.NOURISHING, Allele.WATER, Allele.FIXED),
        STRAND_WRACK(Allele.OVERGROWS, Allele.DRIFTING, Allele.SEEP),
        BLOOD_RUSHES(Allele.PARASITIC, Allele.SEEP, Allele.THORNED),
        NAVE_IVY(Allele.ESSENCE, Allele.CREEPER, Allele.LIGHT),
        CLINKER_MOSS(Allele.SAP, Allele.RHIZOME, Allele.DARK),
        GILT_CLOVER(Allele.CANOPY, Allele.FRUIT, Allele.HOLDS),
        CENSER_WEED(Allele.SOPORIFIC, Allele.BUD, Allele.SPORES),
        RIME_LICHEN(Allele.THORNED, Allele.SESSILE, Allele.FIXED),
        CINDER_RUSH(Allele.WILD, Allele.STALK, Allele.CARRION),
        BRINE_WORT(Allele.HUNGRY, Allele.ROOT, Allele.WATER),
        GEODE_MOSS(Allele.SESSILE, Allele.LEY, Allele.GLOW),
        CURTAIN_VINE(Allele.OVERGROWS, Allele.CREEPER, Allele.DARK),
        CLOISTER_BALM(Allele.NOURISHING, Allele.RUNNER, Allele.SAP);

        /** Whether its carried slot may hold any allele breeding gives, not only what weeds carry. */
        public final boolean rare;
        /** What a far place's growth or a Snare Root now and then carries hidden, at a locus its signature leaves open; null for the rest. */
        public final @org.jspecify.annotations.Nullable Allele carriedRarely;
        private final Map<Locus, Allele> signature = new EnumMap<>(Locus.class);

        Source(boolean rare, Allele... signature)
        {
            this.rare = rare;
            this.carriedRarely = null;
            for (var allele : signature)
                this.signature.put(allele.locus, allele);
        }

        /** A far place's growth or a Snare Root: its signature pure, and now and then one more gene carried hidden. */
        Source(Allele carriedRarely, Allele... signature)
        {
            this.rare = false;
            this.carriedRarely = carriedRarely;
            for (var allele : signature)
                this.signature.put(allele.locus, allele);
        }

        public Map<Locus, Allele> signature()
        {
            return signature;
        }
    }

    /** A strain cut from a weed: the allele it shows at each locus from the plain pools, the other from what weeds carry. */
    public static Genome cut(RandomGenerator random)
    {
        return cut(Source.WEED, random);
    }

    /** A strain cut from wild growth: its signature genes pure, a weed's at every other locus, with rare growth carrying any bred allele. */
    public static Genome cut(Source source, RandomGenerator random)
    {
        var first = new Allele[Locus.values().length];
        var second = new Allele[Locus.values().length];
        for (var locus : Locus.values())
        {
            var signed = source.signature().get(locus);
            if (signed != null)
            {
                first[locus.ordinal()] = signed;
                second[locus.ordinal()] = signed;
                continue;
            }
            var pool = POOLS.get(locus);
            var carried = source.rare ? Allele.bred(locus) : CARRIED.get(locus);
            first[locus.ordinal()] = pool.get(random.nextInt(pool.size()));
            second[locus.ordinal()] = carried.get(random.nextInt(carried.size()));
        }
        if (source.carriedRarely != null && random.nextDouble() < GlebeBalance.PLACE_CARRY_ODDS)
        {
            // Carried, never shown: the allele it pairs with must dominate it, so one that doesn't gives way to one of the pool's that does
            var carried = source.carriedRarely;
            int at = carried.locus.ordinal();
            if (!first[at].dominantOver(carried))
            {
                var over = POOLS.get(carried.locus).stream().filter(allele -> allele.dominantOver(carried)).toList();
                first[at] = over.get(random.nextInt(over.size()));
            }
            second[at] = carried;
        }
        return new Genome(first, second);
    }

    /** A head mob's seed: a weed's strain with one rare gene pure, so it shows and breeds true. */
    public static Genome seed(Allele rare, RandomGenerator random)
    {
        var genome = cut(random);
        return genome.with(rare.locus, rare, true).with(rare.locus, rare, false);
    }
}
