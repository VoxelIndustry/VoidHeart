package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs;
import net.voxelindustry.voidheart.common.invasion.FleshFront;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The buds of a level's gardens and the overgrowths that came of them, saved with it. What stands in the world for one is never saved, and made again wherever it is missing. */
public class OvergrowthState extends SavedData
{
    static final class Bud
    {
        private static final Codec<Bud> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("spot").forGetter(bud -> bud.spot),
                Codec.INT.fieldOf("seed").forGetter(bud -> bud.seed),
                GlebeCodecs.GENOME.listOf().fieldOf("strains").forGetter(bud -> bud.strains),
                Codec.INT.optionalFieldOf("grown", 0).forGetter(bud -> bud.grown),
                Codec.INT.optionalFieldOf("fallen", -1).forGetter(bud -> bud.fallen),
                Codec.BOOL.optionalFieldOf("whole", true).forGetter(bud -> bud.whole),
                Codec.FLOAT.optionalFieldOf("harm", 0F).forGetter(bud -> bud.harm)
        ).apply(instance, Bud::new));

        final BlockPos     spot;
        final int          seed;
        /** The garden's three strains, the one with the most ripe cells first. */
        final List<Genome> strains;
        /** For how many ticks it has grown, and for how many it has lain cut, or below 0 while it stands. */
        int                grown, fallen;
        /** Whether it was cut rather than beaten down, and how hard it has been beaten. */
        boolean            whole;
        float              harm;
        /** Kept as it is for review. Not saved. */
        boolean            held;
        @Nullable GardenBud standing;

        Bud(BlockPos spot, int seed, List<Genome> strains, int grown, int fallen, boolean whole, float harm)
        {
            this.spot = spot;
            this.seed = seed;
            this.strains = strains;
            this.grown = Math.clamp(grown, 0, BudPosture.GROWS);
            this.fallen = fallen;
            this.whole = whole;
            this.harm = harm;
        }
    }

    /** A Barren graft on a Monstrance's stem. */
    static final class Graft
    {
        private static final Codec<Graft> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("held").forGetter(graft -> graft.held),
                Codec.FLOAT.fieldOf("health").forGetter(graft -> graft.health),
                Codec.INT.optionalFieldOf("side", 0).forGetter(graft -> graft.side),
                Codec.INT.optionalFieldOf("paid", 0).forGetter(graft -> graft.paid)
        ).apply(instance, Graft::new));

        /** For how long it has been held, in ticks, what it has left to be beaten, and which side of the stem it is on, a quarter turn each. */
        int       held;
        float     health;
        final int side;
        /** How much Contravoid has gone into the wound. */
        int       paid;
        /** What more it could have taken at once when it last took any, and when that was, by game time. Not saved. */
        int       left;
        long      fed;
        /** For how long it has been shutting, paid in full. Not saved. */
        int       shuts;
        /** When it was last looked for a way in to it and whoever is near last told there is none, and whether there is. Not saved. */
        long      looked, told;
        boolean   shut;
        /** Kept as it is for review. Not saved. */
        boolean   kept;
        @Nullable BarrenGraft standing;

        Graft(int held, float health, int side)
        {
            this(held, health, side, 0);
        }

        private Graft(int held, float health, int side, int paid)
        {
            this.held = Math.max(0, held);
            this.health = Math.clamp(health, 1, GraftRules.HEALTH);
            this.side = Math.floorMod(side, 4);
            this.paid = Math.max(0, paid);
        }

        boolean taken()
        {
            return held >= GraftRules.TAKES;
        }
    }

    /** What makes an overgrowth a daughter garden: it came up where a runner of another rooted, and a flower low on the ground stands for it instead. */
    static final class Daughter
    {
        private static final Codec<Daughter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("mother").forGetter(daughter -> daughter.mother),
                Codec.INT.optionalFieldOf("whorls", DaughterRules.WHORLS).forGetter(daughter -> daughter.body.whorls()),
                Codec.FLOAT.optionalFieldOf("harm", 0F).forGetter(daughter -> daughter.body.harm()),
                Codec.LONG.optionalFieldOf("struck", 0L).forGetter(daughter -> daughter.struck)
        ).apply(instance, Daughter::new));

        /** Where its mother's Monstrance stands. */
        final BlockPos     mother;
        DaughterRules.Body body;
        /** When it was last struck, by game time. */
        long               struck;
        /** Who struck it since it was last whole, how long since it began to snap, or below 0, and until it may again, in ticks. Not saved. */
        final Set<UUID>    cutters = new HashSet<>();
        int                snaps = -1, rests;
        @Nullable DaughterFlower standing;

        Daughter(BlockPos mother)
        {
            this(mother, DaughterRules.WHORLS, 0, 0);
        }

        private Daughter(BlockPos mother, int whorls, float harm, long struck)
        {
            this.mother = mother;
            this.body = new DaughterRules.Body(Math.clamp(whorls, 0, DaughterRules.WHORLS), harm);
            this.struck = struck;
        }
    }

    /** What a Monstrance at Eden throws, from its foot to where it roots, and then to the daughter garden that came up there. */
    static final class Runner
    {
        private static final Codec<Runner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("seed").forGetter(runner -> runner.way.seed()),
                Codec.INT.fieldOf("dx").forGetter(runner -> runner.way.dx()),
                Codec.INT.fieldOf("dz").forGetter(runner -> runner.way.dz()),
                Codec.INT.optionalFieldOf("strain", 1).forGetter(runner -> runner.strain),
                Codec.FLOAT.optionalFieldOf("grown", 0F).forGetter(runner -> runner.grown),
                Codec.FLOAT.optionalFieldOf("harm", 0F).forGetter(runner -> runner.harm),
                BlockPos.CODEC.optionalFieldOf("rooted").forGetter(runner -> Optional.ofNullable(runner.rooted))
        ).apply(instance, Runner::new));

        final RunnerWay    way;
        /** Which of its mother's strains it carries, by its place among them. */
        final int          strain;
        /** How far it has grown, in blocks, and how hard its tip was beaten. */
        float              grown, harm;
        /** Where its daughter stands, or null while it grows. */
        @Nullable BlockPos rooted;
        /** Kept as it is for review. Not saved. */
        boolean            held;
        /** What stands of it where the land is loaded, a piece each. */
        final @Nullable RunnerStretch[] standing;

        Runner(RunnerWay way, int strain)
        {
            this(way.seed(), way.dx(), way.dz(), strain, 0, 0, Optional.empty());
        }

        private Runner(int seed, int dx, int dz, int strain, float grown, float harm, Optional<BlockPos> rooted)
        {
            this.way = new RunnerWay(seed, dx, dz);
            this.strain = strain;
            this.grown = grown;
            this.harm = harm;
            this.rooted = rooted.orElse(null);
            this.standing = new RunnerStretch[way.stretches()];
        }
    }

    /** What a bud opened on, or a daughter garden of one. */
    static final class Overgrowth
    {
        private static final Codec<Overgrowth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("spot").forGetter(overgrowth -> overgrowth.spot),
                Codec.INT.fieldOf("seed").forGetter(overgrowth -> overgrowth.seed),
                GlebeCodecs.GENOME.listOf().fieldOf("strains").forGetter(overgrowth -> overgrowth.strains),
                Codec.LONG.fieldOf("seen").forGetter(overgrowth -> overgrowth.seen),
                Codec.LONG.optionalFieldOf("owed", 0L).forGetter(overgrowth -> overgrowth.owed),
                Codec.INT.optionalFieldOf("age", 0).forGetter(overgrowth -> overgrowth.age),
                Codec.INT.optionalFieldOf("size", 0).forGetter(overgrowth -> overgrowth.size),
                KindTally.Kind.CODEC.listOf().optionalFieldOf("kinds", List.of()).forGetter(overgrowth -> overgrowth.tally.taken()),
                Codec.FLOAT.optionalFieldOf("spread", 0F).forGetter(overgrowth -> overgrowth.spread),
                Graft.CODEC.optionalFieldOf("graft").forGetter(overgrowth -> Optional.ofNullable(overgrowth.graft)),
                Codec.LONG.optionalFieldOf("nuncio", 0L).forGetter(overgrowth -> overgrowth.nuncioAt),
                Daughter.CODEC.optionalFieldOf("daughter").forGetter(overgrowth -> Optional.ofNullable(overgrowth.daughter)),
                Runner.CODEC.listOf().optionalFieldOf("runners", List.of()).forGetter(overgrowth -> overgrowth.runners),
                Codec.INT.optionalFieldOf("runner_in", RunnerRules.FIRST).forGetter(overgrowth -> overgrowth.runnerIn),
                Codec.INT.optionalFieldOf("sated", 0).forGetter(overgrowth -> overgrowth.sated)
        ).apply(instance, Overgrowth::new));

        final BlockPos     spot;
        final int          seed;
        /** The three strains it came of, its founder first. */
        final List<Genome> strains;
        final KindTally    tally;
        /** Its founder as it contests another's ground. */
        final Genome       devours;
        final FleshFront.Edge edge;
        /** How far its Verdure may lie by now, in blocks. */
        float              spread;
        /** When its ground last ticked, and for how long it hasn't without a kind taken for it. */
        long               seen, owed;
        /** For how long it has been opening, up to {@link MonstranceOpening#ENDS}. */
        int                age;
        /** How large it stands: its stage's place, or less with no room for that. */
        int                size;
        /** When it was last struck, and kept as it is for review. Not saved. */
        long               struck;
        boolean            held;
        @Nullable Monstrance standing;
        /** Its Suitors, and how long until the next may go, in ticks. Not saved: those out are gone with their ground, and the next is off soon enough. */
        final List<Suitor> out = new ArrayList<>();
        int                rests = SuitorRules.FIRST;
        /** For how long it wants no new kind after the last it was brought, in ticks. */
        int                sated;
        /** The Changelings called together for its next Espalier, and how long until it looks for three. Not saved. */
        Espaliers.@Nullable Gathering gathering;
        int                graftsIn = EspalierRules.AGAIN;
        /** What it has breathed out that is less than a whole. Not saved. */
        float              leaks;
        /** The Barren graft on its stem, or null. */
        @Nullable Graft    graft;
        /** When its next Nuncio may come, by game time, or 0 before it has come to the Choir. */
        long               nuncioAt;
        /** Its Nuncio, and what share of its health it had when its ground was last loaded. Not saved. */
        @Nullable Nuncio   nuncio;
        float              nuncioHealth = 1;
        /** What makes it one, or null for one that opened out of a bud. */
        final @Nullable Daughter daughter;
        /** Its runners, rooted ones with their daughters' places, and for how long it rests before the next, in ticks. */
        final List<Runner> runners;
        int                runnerIn;
        /** Where it is being looked for ground for the next while that loads, and for how many looks. Not saved. */
        @Nullable BlockPos seeks;
        int                sought;

        Overgrowth(BlockPos spot, int seed, List<Genome> strains, long now)
        {
            this(spot, seed, strains, now, null);
        }

        Overgrowth(BlockPos spot, int seed, List<Genome> strains, long now, @Nullable Daughter daughter)
        {
            this(spot, seed, strains, now, 0, 0, 0, List.of(), 0, Optional.empty(), 0, Optional.ofNullable(daughter), List.of(), RunnerRules.FIRST, 0);
        }

        private Overgrowth(BlockPos spot, int seed, List<Genome> strains, long seen, long owed, int age, int size, List<KindTally.Kind> kinds, float spread,
                Optional<Graft> graft, long nuncioAt, Optional<Daughter> daughter, List<Runner> runners, int runnerIn, int sated)
        {
            this.spot = spot;
            this.seed = seed;
            this.strains = strains;
            this.seen = seen;
            this.owed = owed;
            this.age = age;
            this.size = Math.clamp(size, 0, MonstrancePosture.LARGEST);
            this.daughter = daughter.orElse(null);
            this.runners = new ArrayList<>(runners);
            this.runnerIn = runnerIn;
            this.sated = sated;
            this.tally = new KindTally(kinds, this.daughter == null ? OvergrowthStage.EDEN : OvergrowthStage.NURSERY);
            this.devours = strains.getFirst().bent(Allele.DEVOURS);
            this.edge = new FleshFront.Edge(seed);
            this.spread = spread;
            this.graft = graft.orElse(null);
            this.nuncioAt = nuncioAt;
        }

        /** The same one as if another strain had founded it, for review. */
        Overgrowth foundedBy(Genome founder)
        {
            var others = new ArrayList<>(strains);
            others.set(0, founder);
            var as = new Overgrowth(spot, seed, List.copyOf(others), seen, owed, age, size, tally.taken(), spread, Optional.ofNullable(graft), nuncioAt,
                    Optional.ofNullable(daughter), runners, runnerIn, sated);
            as.standing = standing;
            as.nuncio = nuncio;
            as.held = held;
            as.out.addAll(out);
            as.rests = rests;
            return as;
        }

        /** The flower that stands for it, a {@link Monstrance} or a {@link DaughterFlower}, or null while its ground isn't loaded. */
        @Nullable Headed flower()
        {
            return daughter == null ? standing : daughter.standing;
        }

        /** Whether its Verdure may have come to a place by now. */
        boolean reaches(BlockPos at)
        {
            return edge.distance(at.getX() - spot.getX(), at.getZ() - spot.getZ()) <= spread;
        }
    }

    /** Where an overgrowth was closed: its Verdure turns and falls from there outward, and nothing shows Teeming round it again. */
    static final class Scar
    {
        private static final Codec<Scar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("spot").forGetter(scar -> scar.spot),
                Codec.INT.fieldOf("seed").forGetter(scar -> scar.seed),
                Codec.FLOAT.fieldOf("spread").forGetter(scar -> scar.spread),
                Codec.LONG.fieldOf("began").forGetter(scar -> scar.began),
                Codec.BOOL.optionalFieldOf("daughter", false).forGetter(scar -> scar.daughter)
        ).apply(instance, Scar::new));

        final BlockPos        spot;
        final int             seed;
        /** How far its Verdure lay. */
        final float           spread;
        final FleshFront.Edge edge;
        /** Whether it was but a daughter garden, which leaves its ground as it was. */
        final boolean         daughter;
        /** When it closed, by game time. */
        long                  began;
        /** So long after that it is kept for review, or below 0. Not saved. */
        long                  kept = -1;
        /** What is left of the flower, while there is any. Not saved. */
        @Nullable Monstrance  standing;

        Scar(BlockPos spot, int seed, float spread, long began, boolean daughter)
        {
            this.daughter = daughter;
            this.spot = spot;
            this.seed = seed;
            this.spread = spread;
            this.began = began;
            this.edge = new FleshFront.Edge(seed);
        }

        long elapsed(long now)
        {
            return kept >= 0 ? kept : Math.max(0, now - began);
        }

        float distance(BlockPos at)
        {
            return edge.distance(at.getX() - spot.getX(), at.getZ() - spot.getZ());
        }

        /** For how long the turn has been past a place, in ticks, below 0 before it comes there. */
        long since(long now, BlockPos at)
        {
            return AutumnRules.since(elapsed(now), distance(at));
        }

        /** Whether any of it may still be turning. */
        boolean running(long now)
        {
            return kept >= 0 || elapsed(now) <= AutumnRules.takes(spread);
        }
    }

    public static final Codec<OvergrowthState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Bud.CODEC.listOf().optionalFieldOf("buds", List.of()).forGetter(state -> state.buds),
            Overgrowth.CODEC.listOf().optionalFieldOf("overgrowths", List.of()).forGetter(state -> state.overgrowths),
            Scar.CODEC.listOf().optionalFieldOf("scars", List.of()).forGetter(state -> state.scars)
    ).apply(instance, OvergrowthState::new));

    public static final SavedDataType<OvergrowthState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "overgrowth"), OvergrowthState::new, CODEC, null);

    final List<Bud>        buds        = new ArrayList<>();
    final List<Overgrowth> overgrowths = new ArrayList<>();
    final List<Scar>       scars       = new ArrayList<>();

    public OvergrowthState()
    {
    }

    private OvergrowthState(List<Bud> buds, List<Overgrowth> overgrowths, List<Scar> scars)
    {
        this.scars.addAll(scars);
        this.buds.addAll(buds);
        this.overgrowths.addAll(overgrowths);
    }

    public static OvergrowthState get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether nothing of the overgrowth stands too near a place for another. */
    boolean roomAt(BlockPos spot)
    {
        return !near(spot, TeemingRoll.APART) && !scarred(spot);
    }

    /** Whether one was closed so near a place that no Teeming wakes there. */
    public boolean scarred(BlockPos at)
    {
        for (var scar : scars)
            if (!scar.daughter && scar.spot.closerThan(at, AutumnRules.SCAR))
                return true;
        return false;
    }

    /** What is left where one stood and was closed, or null. */
    @Nullable Scar scar(BlockPos spot)
    {
        for (var scar : scars)
            if (scar.spot.equals(spot))
                return scar;
        return null;
    }

    /** The one closed whose Verdure lay over a place and may still be turning, or null. */
    @Nullable Scar turning(BlockPos at, long now)
    {
        for (var scar : scars)
            if (scar.running(now) && scar.distance(at) <= scar.spread)
                return scar;
        return null;
    }

    /** Whether a bud or what one opened on stands within so many blocks of a place. */
    boolean near(BlockPos to, double within)
    {
        return buds.stream().anyMatch(bud -> bud.spot.closerThan(to, within)) || overgrowths.stream().anyMatch(overgrowth -> overgrowth.spot.closerThan(to, within));
    }

    /** The overgrowth whose Monstrance stands at a place, or null. */
    @Nullable Overgrowth founded(BlockPos spot)
    {
        for (var overgrowth : overgrowths)
            if (overgrowth.spot.equals(spot))
                return overgrowth;
        return null;
    }

    /** The overgrowth whose Verdure reaches a place, the nearest of several, or null. */
    @Nullable Overgrowth over(BlockPos at)
    {
        Overgrowth nearest = null;
        for (var overgrowth : overgrowths)
            if (overgrowth.reaches(at) && (nearest == null || overgrowth.spot.distSqr(at) < nearest.spot.distSqr(at)))
                nearest = overgrowth;
        return nearest;
    }

    /** The one a Monstrance stands for nearest a place, or null. */
    @Nullable Overgrowth nearestOpen(BlockPos to)
    {
        return nearest(to, false);
    }

    /** The daughter garden nearest a place, or null. */
    @Nullable Overgrowth nearestDaughter(BlockPos to)
    {
        return nearest(to, true);
    }

    private @Nullable Overgrowth nearest(BlockPos to, boolean daughters)
    {
        return overgrowths.stream().filter(overgrowth -> overgrowth.daughter != null == daughters).min(java.util.Comparator.comparingDouble(overgrowth -> overgrowth.spot.distSqr(to))).orElse(null);
    }

    @Nullable Bud nearest(BlockPos to)
    {
        return buds.stream().min(java.util.Comparator.comparingDouble(bud -> bud.spot.distSqr(to))).orElse(null);
    }
}
