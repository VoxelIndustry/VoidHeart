package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A war in full, so that one taken up again goes on second for second as it would have. What follows from its world, such as its map, isn't written.
 */
final class WarCodec
{
    private static final Codec<Set<Trait>> TRAITS = Doctrine.byName(Trait.values()).listOf()
            .xmap(traits -> traits.isEmpty() ? Set.of() : EnumSet.copyOf(traits), traits -> traits.stream().sorted().toList());

    private static final Codec<Troop> OWN = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(Troop::name),
            Codec.DOUBLE.fieldOf("health").forGetter(Troop::health),
            Codec.DOUBLE.fieldOf("blow").forGetter(Troop::blow),
            Codec.DOUBLE.fieldOf("interval").forGetter(Troop::interval),
            Codec.DOUBLE.fieldOf("armour").forGetter(Troop::armour),
            Codec.DOUBLE.fieldOf("speed").forGetter(Troop::speed),
            Codec.INT.fieldOf("width").forGetter(Troop::width),
            Doctrine.byName(Harm.values()).fieldOf("harm").forGetter(Troop::harm),
            Codec.DOUBLE.fieldOf("physical").forGetter(Troop::physicalTaken),
            Codec.DOUBLE.fieldOf("fire").forGetter(Troop::fireTaken),
            Codec.DOUBLE.fieldOf("magic").forGetter(Troop::magicTaken),
            Codec.DOUBLE.fieldOf("mend").forGetter(Troop::mend),
            Codec.DOUBLE.fieldOf("kill_mend").forGetter(Troop::killMend),
            Codec.DOUBLE.fieldOf("bite_mend").forGetter(Troop::biteMend),
            Codec.DOUBLE.fieldOf("spines").forGetter(Troop::spines),
            TRAITS.fieldOf("traits").forGetter(Troop::traits)
    ).apply(instance, Troop::new));

    /** The world's own go by their name alone. */
    static final Codec<Troop> TROOP = Codec.either(Codec.STRING, OWN).comapFlatMap(
            either -> either.map(Defenders::named, DataResult::success),
            troop -> Defenders.named(troop.name()).result().filter(troop::equals).<Either<String, Troop>>map(own -> Either.left(own.name())).orElse(Either.right(troop)));

    private static final Codec<Rank> RANK = RecordCodecBuilder.create(instance -> instance.group(
            TROOP.fieldOf("troop").forGetter(rank -> rank.troop),
            Codec.INT.fieldOf("mustered").forGetter(rank -> rank.mustered),
            Codec.DOUBLE.fieldOf("pool").forGetter(rank -> rank.pool)
    ).apply(instance, (troop, mustered, pool) ->
    {
        var rank = new Rank(troop, mustered);
        rank.pool = pool;
        return rank;
    }));

    /** Where a squad is and goes. */
    private record Way(int at, int from, int bound, double onTheWay, double crossing, int dest, int aim, int shunned)
    {
        private static final Codec<Way> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("at").forGetter(Way::at),
                Codec.INT.fieldOf("from").forGetter(Way::from),
                Codec.INT.fieldOf("bound").forGetter(Way::bound),
                Codec.DOUBLE.fieldOf("on_the_way").forGetter(Way::onTheWay),
                Codec.DOUBLE.fieldOf("crossing").forGetter(Way::crossing),
                Codec.INT.fieldOf("dest").forGetter(Way::dest),
                Codec.INT.fieldOf("aim").forGetter(Way::aim),
                Codec.INT.fieldOf("shunned").forGetter(Way::shunned)
        ).apply(instance, Way::new));

        private static Way of(Squad squad)
        {
            return new Way(squad.at, squad.from, squad.bound, squad.onTheWay, squad.crossing, squad.dest, squad.aim, squad.shunned);
        }

        private void lay(Squad squad)
        {
            squad.at = at;
            squad.from = from;
            squad.bound = bound;
            squad.onTheWay = onTheWay;
            squad.crossing = crossing;
            squad.dest = dest;
            squad.aim = aim;
            squad.shunned = shunned;
        }
    }

    private static final Codec<Squad> SQUAD = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(squad -> squad.id),
            Codec.INT.fieldOf("score").forGetter(squad -> squad.score),
            Doctrine.CODEC.optionalFieldOf("doctrine").forGetter(squad -> Optional.ofNullable(squad.doctrine)),
            RANK.listOf().fieldOf("ranks").forGetter(squad -> squad.ranks),
            Codec.DOUBLE.listOf().fieldOf("woes").forGetter(squad -> Arrays.stream(squad.woes).boxed().toList()),
            Way.CODEC.fieldOf("way").forGetter(Way::of),
            Codec.INT.fieldOf("waited").forGetter(squad -> squad.waited),
            Codec.INT.fieldOf("rested").forGetter(squad -> squad.rested),
            Codec.INT.fieldOf("marks").forGetter(squad -> bits(squad.posted, squad.champion, squad.broken, squad.slipping, squad.unseen))
    ).apply(instance, (id, score, doctrine, ranks, woes, way, waited, rested, marks) ->
    {
        var squad = new Squad(id, score, doctrine.orElse(null), ranks, way.at(), bit(marks, 0));
        for (int woe = 0; woe < Math.min(woes.size(), squad.woes.length); woe++)
            squad.woes[woe] = woes.get(woe);
        way.lay(squad);
        squad.waited = waited;
        squad.rested = rested;
        squad.champion = bit(marks, 1);
        squad.broken = bit(marks, 2);
        squad.slipping = bit(marks, 3);
        squad.unseen = bit(marks, 4);
        return squad;
    }));

    /** What a front holds beside the land it is. */
    private record Held(int marks, int taking, int foughtFor, int razedFor, double steeped, double scar, double walls, double works, double levy,
                        Optional<Aid> aid, int aidRest)
    {
        private static final Codec<Held> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("marks").forGetter(Held::marks),
                Codec.INT.optionalFieldOf("taking", 0).forGetter(Held::taking),
                Codec.INT.optionalFieldOf("fought_for", 0).forGetter(Held::foughtFor),
                Codec.INT.optionalFieldOf("razed_for", 0).forGetter(Held::razedFor),
                Codec.DOUBLE.optionalFieldOf("steeped", 0D).forGetter(Held::steeped),
                Codec.DOUBLE.optionalFieldOf("scar", 0D).forGetter(Held::scar),
                Codec.DOUBLE.optionalFieldOf("walls", 0D).forGetter(Held::walls),
                Codec.DOUBLE.optionalFieldOf("works", 0D).forGetter(Held::works),
                Codec.DOUBLE.optionalFieldOf("levy", 0D).forGetter(Held::levy),
                Doctrine.byName(Aid.values()).optionalFieldOf("aid").forGetter(Held::aid),
                Codec.INT.optionalFieldOf("aid_rest", 0).forGetter(Held::aidRest)
        ).apply(instance, Held::new));

        private static Held of(Front front)
        {
            return new Held(bits(front.held, front.seen, front.watched, front.harried), front.taking, front.foughtFor, front.razedFor, front.steeped, front.scar, front.walls,
                    front.works, front.levy, Optional.ofNullable(front.aid), front.aidRest);
        }

        private void lay(Front front)
        {
            front.held = bit(marks, 0);
            front.seen = bit(marks, 1);
            front.watched = bit(marks, 2);
            front.harried = bit(marks, 3);
            front.taking = taking;
            front.foughtFor = foughtFor;
            front.razedFor = razedFor;
            front.steeped = steeped;
            front.scar = scar;
            front.walls = walls;
            front.works = works;
            front.levy = levy;
            front.aid = aid.orElse(null);
            front.aidRest = aidRest;
        }
    }

    private static final Codec<Report> REPORT = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("second").forGetter(Report::second),
            Doctrine.byName(Report.Kind.values()).fieldOf("kind").forGetter(Report::kind),
            Codec.INT.fieldOf("territory").forGetter(Report::territory),
            Codec.INT.fieldOf("score").forGetter(Report::score),
            Doctrine.byName(Undoing.values()).optionalFieldOf("undoing").forGetter(report -> Optional.ofNullable(report.undoing())),
            Doctrine.byName(Lesson.values()).optionalFieldOf("lesson").forGetter(report -> Optional.ofNullable(report.lesson())),
            Doctrine.byName(Alarm.values()).optionalFieldOf("alarm").forGetter(report -> Optional.ofNullable(report.alarm())),
            Doctrine.byName(Aid.values()).optionalFieldOf("aid").forGetter(report -> Optional.ofNullable(report.aid()))
    ).apply(instance, (second, kind, territory, score, undoing, lesson, alarm, aid) ->
            new Report(second, kind, territory, score, undoing.orElse(null), lesson.orElse(null), alarm.orElse(null), aid.orElse(null))));

    /** What a war counts beside its squads and fronts. */
    record Count(int second, int nextId, int fallen, double drunk, boolean championRose, boolean championFell, List<Integer> championFoes, Storm storm, int warnedAt, int warnings)
    {
        private static final Codec<Count> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("second").forGetter(Count::second),
                Codec.INT.fieldOf("next_id").forGetter(Count::nextId),
                Codec.INT.fieldOf("fallen").forGetter(Count::fallen),
                Codec.DOUBLE.fieldOf("drunk").forGetter(Count::drunk),
                Codec.BOOL.fieldOf("champion_rose").forGetter(Count::championRose),
                Codec.BOOL.optionalFieldOf("champion_fell", false).forGetter(Count::championFell),
                Codec.INT.listOf().optionalFieldOf("champion_foes", List.of()).forGetter(Count::championFoes),
                Doctrine.byName(Storm.values()).optionalFieldOf("storm", Storm.NONE).forGetter(Count::storm),
                Codec.INT.optionalFieldOf("warned_at", 0).forGetter(Count::warnedAt),
                Codec.INT.optionalFieldOf("warnings", 0).forGetter(Count::warnings)
        ).apply(instance, Count::new));
    }

    static final Codec<War> WAR = RecordCodecBuilder.create(instance -> instance.group(
            WorldSpec.CODEC.fieldOf("world").forGetter(war -> war.plan.spec()),
            Codec.LONG.fieldOf("seed").forGetter(war -> war.seed),
            Codec.DOUBLE.fieldOf("pour").forGetter(War::pour),
            Codec.INT.optionalFieldOf("beaten", 0).forGetter(war -> war.beaten),
            Count.CODEC.fieldOf("count").forGetter(War::count),
            Doctrine.byName(Alarm.values()).fieldOf("alarm").forGetter(war -> war.alarm),
            Doctrine.byName(War.Outcome.values()).fieldOf("outcome").forGetter(war -> war.outcome),
            Held.CODEC.listOf().fieldOf("fronts").forGetter(war -> Arrays.stream(war.fronts).map(Held::of).toList()),
            SQUAD.listOf().fieldOf("army").forGetter(war -> war.army),
            SQUAD.listOf().fieldOf("defenders").forGetter(war -> war.world),
            REPORT.listOf().fieldOf("chronicle").forGetter(war -> war.chronicle),
            Codec.DOUBLE.listOf().fieldOf("lessons").forGetter(war -> war.lessons.saved())
    ).apply(instance, WarCodec::read));

    private WarCodec()
    {
    }

    private static War read(WorldSpec world, long seed, double pour, int beaten, Count count, Alarm alarm, War.Outcome outcome, List<Held> fronts, List<Squad> army,
                            List<Squad> defenders, List<Report> chronicle, List<Double> lessons)
    {
        // Laid over a war just begun, which has worked out again what never changes in it
        var war = new War(WorldPlan.of(world), seed, pour, new Past(beaten, List.of()));
        for (int territory = 0; territory < Math.min(fronts.size(), war.fronts.length); territory++)
            fronts.get(territory).lay(war.fronts[territory]);
        war.lay(count, alarm, outcome);
        war.army.addAll(army);
        war.world.clear();
        war.world.addAll(new ArrayList<>(defenders));
        war.chronicle.addAll(chronicle);
        war.lessons.lay(lessons);
        return war;
    }

    private static int bits(boolean... marks)
    {
        int bits = 0;
        for (int mark = 0; mark < marks.length; mark++)
            bits |= marks[mark] ? 1 << mark : 0;
        return bits;
    }

    private static boolean bit(int marks, int mark)
    {
        return (marks >> mark & 1) != 0;
    }
}
