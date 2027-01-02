package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * How a war went, worked out from its chronicle once it is over, for whoever waged it to learn from.
 *
 * @param learned what the world learned, in the order it did
 * @param cut     the loss that left the most land without a way back to the landing
 */
public record Account(Optional<Undone> undone, List<Lesson> learned, Optional<Cut> cut, Optional<Hint> hint)
{
    public static final Codec<Account> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Undone.CODEC.optionalFieldOf("undone").forGetter(Account::undone),
            Doctrine.byName(Lesson.values()).listOf().optionalFieldOf("learned", List.of()).forGetter(Account::learned),
            Cut.CODEC.optionalFieldOf("cut").forGetter(Account::cut),
            Doctrine.byName(Hint.values()).optionalFieldOf("hint").forGetter(Account::hint)
    ).apply(instance, Account::new));

    /** What undid more of its squads than anything else, and of the ground or of a lesson which. */
    public record Undone(Undoing undoing, Optional<Footing> footing, Optional<Lesson> lesson)
    {
        private static final Codec<Undone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Doctrine.byName(Undoing.values()).fieldOf("undoing").forGetter(Undone::undoing),
                Doctrine.byName(Footing.values()).optionalFieldOf("footing").forGetter(Undone::footing),
                Doctrine.byName(Lesson.values()).optionalFieldOf("lesson").forGetter(Undone::lesson)
        ).apply(instance, Undone::new));
    }

    /** @param deep whether a good part of what was held went with it */
    public record Cut(int territory, boolean deep)
    {
        private static final Codec<Cut> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("territory").forGetter(Cut::territory),
                Codec.BOOL.optionalFieldOf("deep", false).forGetter(Cut::deep)
        ).apply(instance, Cut::new));
    }

    /** How much must be cut off for a loss to be told of, in territories, and what share of all that was held makes it a deep one. */
    private static final int    LEAST_CUT = 2;
    private static final double DEEP_CUT  = 0.3;

    public Account
    {
        learned = List.copyOf(learned);
    }

    public boolean empty()
    {
        return undone.isEmpty() && learned.isEmpty() && cut.isEmpty() && hint.isEmpty();
    }

    /** @param roles what the squads of a score were sent to do, null where nobody knows any more */
    static Account of(WorldPlan plan, List<Report> chronicle, IntFunction<@Nullable Role> roles)
    {
        var undone = undone(plan, chronicle, roles);
        var cut = cut(plan, chronicle);
        var learned = chronicle.stream().map(Report::lesson).filter(Objects::nonNull).distinct().toList();
        return new Account(undone, learned, cut, hint(sent(chronicle, roles), undone, cut));
    }

    private static List<Role> sent(List<Report> chronicle, IntFunction<@Nullable Role> roles)
    {
        return chronicle.stream().filter(line -> line.kind() == Report.Kind.LANDED).map(line -> roles.apply(line.score())).filter(Objects::nonNull).distinct().toList();
    }

    private static Optional<Hint> hint(List<Role> sent, Optional<Undone> undone, Optional<Cut> cut)
    {
        if (!sent.isEmpty() && sent.stream().noneMatch(Role::takesLand))
            return Optional.of(Hint.TAKERS);
        if (cut.isPresent() && cut.get().deep)
            return Optional.of(sent.contains(Role.GARRISON) ? Hint.ESCORT : Hint.GARRISON);
        return undone.map(by -> Hint.against(by.undoing, by.footing.orElse(null)));
    }

    private static Optional<Undone> undone(WorldPlan plan, List<Report> chronicle, IntFunction<@Nullable Role> roles)
    {
        // Scouts run from every fight, whatever they meet in it
        var thrownBack = chronicle.stream().filter(line -> line.undoing() != null && roles.apply(line.score()) != Role.SCOUT).toList();
        return commonest(thrownBack, Report::undoing).map(undoing ->
        {
            var by = thrownBack.stream().filter(line -> line.undoing() == undoing).toList();
            return new Undone(undoing, undoing == Undoing.GROUND ? commonest(by, line -> Footing.of(plan.spec().land(), plan.territory(line.territory()).ground())) : Optional.empty(),
                    undoing == Undoing.LEARNED ? commonest(by, Report::lesson) : Optional.empty());
        });
    }

    private static <T extends Enum<T>> Optional<T> commonest(List<Report> lines, Function<Report, @Nullable T> what)
    {
        return lines.stream().map(what).filter(Objects::nonNull).collect(Collectors.groupingBy(one -> one, Collectors.counting())).entrySet().stream()
                .max(Comparator.<Map.Entry<T, Long>>comparingLong(Map.Entry::getValue).thenComparing(one -> -one.getKey().ordinal()))
                .map(Map.Entry::getKey);
    }

    private static Optional<Cut> cut(WorldPlan plan, List<Report> chronicle)
    {
        var held = new boolean[plan.size()];
        held[plan.landing()] = true;
        Cut worst = null;
        int most = LEAST_CUT - 1;
        for (var line : chronicle)
        {
            if (line.kind() != Report.Kind.TOOK && line.kind() != Report.Kind.LOST)
                continue;
            int before = joined(plan, held);
            held[line.territory()] = line.kind() == Report.Kind.TOOK;
            int gone = before - 1 - joined(plan, held);
            if (line.territory() == plan.landing() || gone <= most)
                continue;
            most = gone;
            worst = new Cut(line.territory(), gone >= DEEP_CUT * before);
        }
        return Optional.ofNullable(worst);
    }

    private static int joined(WorldPlan plan, boolean[] held)
    {
        var joined = Chain.joined(plan, territory -> held[territory]);
        return (int) IntStream.range(0, joined.length).filter(territory -> joined[territory]).count();
    }
}
