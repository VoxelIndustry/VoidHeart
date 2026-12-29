package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Which researches a strain's genes wait on before its scion takes. Pure, and unit tested. */
public final class GlebeStudies
{
    public static final Identifier CLIMBING_THINGS = Identifier.fromNamespaceAndPath(MODID, "climbing_things");
    public static final Identifier LAMMAS = Identifier.fromNamespaceAndPath(MODID, "lammas");
    public static final Identifier ROGATION = Identifier.fromNamespaceAndPath(MODID, "rogation");
    public static final Identifier TARES = Identifier.fromNamespaceAndPath(MODID, "tares");
    public static final Identifier HUNGRY_GROUND = Identifier.fromNamespaceAndPath(MODID, "hungry_ground");
    public static final Identifier THORNS_AND_THISTLES = Identifier.fromNamespaceAndPath(MODID, "thorns_and_thistles");
    public static final Identifier SPORT = Identifier.fromNamespaceAndPath(MODID, "sport");
    /** What has a Trellis see a bower in what stands round it. */
    public static final Identifier THE_BOWER = Identifier.fromNamespaceAndPath(MODID, "the_bower");

    public static final Identifier THE_SHORES = Identifier.fromNamespaceAndPath(MODID, "the_shores");

    private GlebeStudies()
    {
    }

    /**
     * The first research a planter still lacks before a strain takes, or null when they have every one it waits on: Climbing Things for every habit but
     * the carpet and for spores and rhizomes, Lammas for sap, essence and spores yields, Thorns and Thistles for the Armed one, Rogation for the border tempers and Symbiont, Tares for Overgrows
     * and Parasitic, Hungry Ground for the Carrion feed and the Hungry temper, The Shores for the Blood feed, Sport for the Wild and Teeming steadiness. Drifting, which weeds show, waits on none. What a weed shows never waits on any.
     * An addon's gene waits on the research it names.
     */
    public static @Nullable Identifier unstudied(Genome genome, java.util.Collection<Identifier> completed)
    {
        for (var gate : GATES)
        {
            if (!completed.contains(gate.research()) && gate.alleles().contains(genome.expressed(gate.locus())))
                return gate.research();
        }
        for (var locus : Locus.values())
        {
            var brought = genome.expressed(locus).brought();
            if (brought != null && !completed.contains(brought.research()))
                return brought.research();
        }
        return null;
    }

    private record Gate(Identifier research, Locus locus, java.util.Set<Allele> alleles)
    {
    }

    private static final java.util.List<Gate> GATES = java.util.List.of(
            new Gate(CLIMBING_THINGS, Locus.HABIT, java.util.Set.of(Allele.CREEPER, Allele.STALK, Allele.CANOPY, Allele.ROOT)),
            new Gate(CLIMBING_THINGS, Locus.SPREAD, java.util.Set.of(Allele.SPORE, Allele.RHIZOME)),
            new Gate(LAMMAS, Locus.YIELD, java.util.Set.of(Allele.SAP, Allele.ESSENCE, Allele.SPORES)),
            new Gate(THORNS_AND_THISTLES, Locus.YIELD, java.util.Set.of(Allele.ARMED)),
            new Gate(ROGATION, Locus.TEMPER, java.util.Set.of(Allele.THORNED, Allele.SOPORIFIC, Allele.NOURISHING)),
            new Gate(ROGATION, Locus.RIVALRY, java.util.Set.of(Allele.SYMBIONT)),
            new Gate(TARES, Locus.RIVALRY, java.util.Set.of(Allele.OVERGROWS, Allele.PARASITIC)),
            new Gate(HUNGRY_GROUND, Locus.FEED, java.util.Set.of(Allele.CARRION)),
            new Gate(THE_SHORES, Locus.FEED, java.util.Set.of(Allele.BLOOD)),
            new Gate(HUNGRY_GROUND, Locus.TEMPER, java.util.Set.of(Allele.HUNGRY)),
            new Gate(SPORT, Locus.STEADINESS, java.util.Set.of(Allele.WILD, Allele.TEEMING)));
}
