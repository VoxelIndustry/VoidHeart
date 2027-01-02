package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Pits armies against hundreds of worlds to see whether what they are made of and told to do changes who wins, and hunts for one that beats them all. Run
 * with {@code CONQUEST_SWEEP=true}, the report goes to build/conquest-preview/sweep.txt.
 */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class ConquestSweep
{
    private static final int LONGEST      = 6 * 3600;
    private static final int DRAWN_ORDERS = 40;
    private static final List<Army.Home> LINES = List.of(Army.Home.of(1, 2), Army.Home.of(1, 4), Army.Home.of(2, 2), Army.Home.of(2, 4), Army.Home.of(3, 4), Army.Home.of(4, 4));

    record Fought(Army army, WorldSpec spec, War war)
    {
    }

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        for (var size : WorldSize.values())
            pitch(report, size, size == WorldSize.MIDDLING ? 3 : 1);
        lines(report, LINES);
        doctrines(report);
        hunt(report, 16, 8, Army.Home.of(1, 4));
        hunt(report, 16, 8, Army.Home.PLAIN);
        var file = Path.of("build/conquest-preview/sweep.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }

    static List<WorldPlan> worlds(WorldSize size, int each)
    {
        var plans = new ArrayList<WorldPlan>();
        for (var people : People.values())
            for (var land : Land.values())
                for (int seed = 0; seed < each; seed++)
                    plans.add(WorldPlan.of(WorldSpec.of(7919L * seed + people.ordinal() * 31 + land.ordinal(), size, land, people)));
        return plans;
    }

    static List<Fought> fight(List<Army> armies, List<WorldPlan> worlds)
    {
        return fight(armies, worlds, Army.Home.PLAIN);
    }

    static List<Fought> fight(List<Army> armies, List<WorldPlan> worlds, Army.Home home)
    {
        return IntStream.range(0, armies.size() * worlds.size()).parallel().mapToObj(index ->
        {
            var army = armies.get(index / worlds.size());
            var plan = worlds.get(index % worlds.size());
            return new Fought(army, plan.spec(), army.wage(plan, plan.spec().seed(), LONGEST, home, war ->
            {
            }));
        }).toList();
    }

    static void pitch(StringBuilder report, WorldSize size, int each)
    {
        long start = System.nanoTime();
        var fights = fight(Army.made(), worlds(size, each));
        report.append(String.format("%n== %s worlds, %d wars in %.1f s%n", size, fights.size(), (System.nanoTime() - start) / 1e9));
        report.append(String.format("%-18s %5s %5s %5s %6s %6s %6s |", "army", "won", "lost", "stuck", "h won", "h lost", "held"));
        for (var people : People.values())
            report.append(String.format(" %5.5s", people));
        report.append(" |");
        for (var land : Land.values())
            report.append(String.format(" %5.5s", land));
        report.append(String.format("%n"));
        for (var army : Army.made())
            row(report, army.name(), fights.stream().filter(fought -> fought.army.name().equals(army.name())).toList());
        row(report, "all", fights);
        var byStrength = new EnumMap<Strength, List<Fought>>(Strength.class);
        for (var fought : fights)
            for (var strength : fought.spec.strengths())
                byStrength.computeIfAbsent(strength, any -> new ArrayList<>()).add(fought);
        byStrength.forEach((strength, held) -> row(report, strength.name(), held));
        undoings(report, fights);
    }

    /** The same armies from one line to four, for what more of a factory is worth. */
    static void lines(StringBuilder report, List<Army.Home> homes)
    {
        for (var size : WorldSize.values())
        {
            var worlds = worlds(size, 1);
            var armies = Army.made();
            report.append(String.format("%n== %s worlds by lines and their arms, won and hours to win%n%-18s", size, "army"));
            homes.forEach(home -> report.append(String.format(" %12s", home.lines() + " of " + home.arms())));
            var fights = homes.stream().map(home -> fight(armies, worlds, home)).toList();
            for (var army : armies)
                lineRow(report, army.name(), fights.stream().map(all -> all.stream().filter(fought -> fought.army == army).toList()).toList());
            lineRow(report, "all", fights);
            report.append(System.lineSeparator());
        }
    }

    private static void lineRow(StringBuilder report, String name, List<List<Fought>> fights)
    {
        report.append(String.format("%n%-18s", name));
        fights.forEach(own -> report.append(String.format(" %5.0f%% %5.2f", 100 * rate(own), hours(own, War.Outcome.WON))));
    }

    private static void undoings(StringBuilder report, List<Fought> fights)
    {
        var counted = new EnumMap<Undoing, Integer>(Undoing.class);
        for (var fought : fights)
            for (var line : fought.war.chronicle())
                if (line.undoing() != null)
                    counted.merge(line.undoing(), 1, Integer::sum);
        report.append("undone by: ").append(counted).append(System.lineSeparator());
    }

    private static void row(StringBuilder report, String name, List<Fought> fights)
    {
        report.append(String.format("%-18s %4.0f%% %4.0f%% %4.0f%% %6.2f %6.2f %5.0f%% |", name, 100 * rate(fights), 100 * share(fights, War.Outcome.LOST),
                100 * share(fights, War.Outcome.FOUGHT), hours(fights, War.Outcome.WON), hours(fights, War.Outcome.LOST),
                100 * fights.stream().mapToDouble(fought -> fought.war.heldShare()).average().orElse(0)));
        rates(report, fights, People.values(), fought -> fought.spec.people());
        report.append(" |");
        rates(report, fights, Land.values(), fought -> fought.spec.land());
        report.append(String.format("%n"));
    }

    private static double hours(List<Fought> fights, War.Outcome outcome)
    {
        return fights.stream().filter(fought -> fought.war.outcome() == outcome).mapToInt(fought -> fought.war.second()).average().orElse(0) / 3600;
    }

    private static <T> void rates(StringBuilder report, List<Fought> fights, T[] kinds, Function<Fought, T> kind)
    {
        for (var each : kinds)
            report.append(String.format(" %4.0f%%", 100 * rate(fights.stream().filter(fought -> kind.apply(fought) == each).toList())));
    }

    static double rate(List<Fought> fights)
    {
        return share(fights, War.Outcome.WON);
    }

    private static double share(List<Fought> fights, War.Outcome outcome)
    {
        return fights.stream().filter(fought -> fought.war.outcome() == outcome).count() / (double) Math.max(1, fights.size());
    }

    /** The same bodies under their own orders, under one order for all, and under drawn ones. */
    static void doctrines(StringBuilder report)
    {
        report.append(String.format("%n== the same bodies under other orders, middling worlds%n%-18s %5s %5s | drawn: %5s %5s %5s%n", "army", "own", "one", "least", "half", "most"));
        var worlds = worlds(WorldSize.MIDDLING, 2);
        var random = new SplittableRandom(8);
        var onward = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null);
        for (var army : Army.made())
        {
            if (army.scores().size() == 1)
                continue;
            var ordered = new ArrayList<>(List.of(army, army.all(onward)));
            for (int draw = 0; draw < DRAWN_ORDERS; draw++)
                ordered.add(army.reordered(random));
            var fights = fight(ordered, worlds);
            var rates = IntStream.range(0, ordered.size())
                    .mapToObj(index -> 100 * rate(fights.subList(index * worlds.size(), (index + 1) * worlds.size()))).toList();
            var drawn = rates.subList(2, rates.size()).stream().sorted().toList();
            report.append(String.format("%-18s %4.0f%% %4.0f%% |        %4.0f%% %4.0f%% %4.0f%%%n", army.name(), rates.get(0), rates.get(1), drawn.getFirst(),
                    drawn.get(drawn.size() / 2), drawn.getLast()));
        }
    }

    /** A hill climb from many drawn armies, for the best that anybody could come up with. */
    static void hunt(StringBuilder report, int climbers, int climbs, Army.Home home)
    {
        var worlds = worlds(WorldSize.MIDDLING, 1);
        var random = new SplittableRandom(4);
        var best = new ArrayList<Map.Entry<Army, Double>>();
        var drawn = IntStream.range(0, climbers * 4).mapToObj(index -> Army.drawn(random)).toList();
        var rated = rated(drawn, worlds, home);
        rated.sort(Map.Entry.<Army, Double>comparingByValue().reversed());
        report.append(String.format("%n== hunt from %d lines: drawn armies win %.0f%% at the median, %.0f%% at best%n", home.lines(), 100 * rated.get(rated.size() / 2).getValue(),
                100 * rated.getFirst().getValue()));
        best.addAll(rated.subList(0, climbers));
        for (int climb = 0; climb < climbs; climb++)
        {
            var next = best.stream().map(entry -> entry.getKey().changed(random)).toList();
            best.addAll(rated(next, worlds, home));
            best.sort(Map.Entry.<Army, Double>comparingByValue().reversed());
            while (best.size() > climbers)
                best.removeLast();
        }
        var others = worlds(WorldSize.MIDDLING, 4);
        for (var entry : best.subList(0, 4))
        {
            var fights = fight(List.of(entry.getKey().named("hunted")), others, home);
            report.append(String.format("climbed to %.0f%%, on other worlds:%n", 100 * entry.getValue()));
            row(report, "hunted", fights);
            report.append(entry.getKey().told());
        }
    }

    static List<Map.Entry<Army, Double>> rated(List<Army> armies, List<WorldPlan> worlds, Army.Home home)
    {
        var fights = fight(armies, worlds, home);
        var rated = new ArrayList<Map.Entry<Army, Double>>();
        for (int index = 0; index < armies.size(); index++)
        {
            var own = fights.subList(index * worlds.size(), (index + 1) * worlds.size());
            // Land held tells two armies apart that win as often
            rated.add(Map.entry(armies.get(index), rate(own) + 0.05 * own.stream().mapToDouble(fought -> fought.war.heldShare()).average().orElse(0)));
        }
        return rated;
    }
}
