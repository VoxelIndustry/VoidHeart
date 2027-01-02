package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.factory.Pace;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

/**
 * How much oftener the sweep's armies win with Firstlight set in their drum, their perch and their core, each alone and then together. Run with
 * {@code CONQUEST_SWEEP=true}, the report goes to build/conquest-preview/daylight.txt.
 */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class DaylightSweep
{
    private static final int LONGEST = 6 * 3600;

    private record Bought(String name, int squads, double quick, boolean deep)
    {
        War wage(Army army, WorldPlan plan, int lines)
        {
            var sent = army.inSquadsOf(squads);
            var home = Army.Home.of(lines, Army.Home.PLAIN.arms());
            return sent.wage(plan, plan.spec().seed(), LONGEST, new Army.Home(home.perches(), lines, home.arms(), quick, deep), war ->
            {
            });
        }
    }

    private static final List<Bought> BOUGHT = List.of(
            new Bought("squads of 8", MusterBalance.LEAST, 1, false),
            new Bought("plain", MusterBalance.MOST, 1, false),
            new Bought("drum", MusterBalance.MOST, Pace.QUICK, false),
            new Bought("perch", MusterBalance.GREATER, 1, false),
            new Bought("core", MusterBalance.MOST, 1, true),
            new Bought("all", MusterBalance.GREATER, Pace.QUICK, true));

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        for (var size : WorldSize.values())
            for (int lines = 1; lines <= Army.Home.PLAIN.lines(); lines++)
                pitch(report, size, lines);
        var file = Path.of("build/conquest-preview/daylight.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }

    private static void pitch(StringBuilder report, WorldSize size, int lines)
    {
        var worlds = ConquestSweep.worlds(size, 1);
        var armies = Army.made();
        report.append(String.format("%n== %s worlds from %d lines, won and hours to win%n%-18s", size, lines, "army"));
        BOUGHT.forEach(bought -> report.append(String.format(" %12s", bought.name)));
        var fights = BOUGHT.stream().map(bought -> fight(armies, worlds, bought, lines)).toList();
        for (int army = 0; army <= armies.size(); army++)
        {
            boolean all = army == armies.size();
            report.append(String.format("%n%-18s", all ? "all" : armies.get(army).name()));
            for (var wars : fights)
                told(report, all ? wars : wars.subList(army * worlds.size(), (army + 1) * worlds.size()));
        }
        report.append(System.lineSeparator());
    }

    private static List<War> fight(List<Army> armies, List<WorldPlan> worlds, Bought bought, int lines)
    {
        return IntStream.range(0, armies.size() * worlds.size()).parallel().mapToObj(index ->
        {
            return bought.wage(armies.get(index / worlds.size()), worlds.get(index % worlds.size()), lines);
        }).toList();
    }

    private static void told(StringBuilder report, List<War> wars)
    {
        var won = wars.stream().filter(war -> war.outcome() == War.Outcome.WON).toList();
        report.append(String.format(" %5.0f%% %5.2f", 100D * won.size() / wars.size(), won.stream().mapToInt(War::second).average().orElse(0) / 3600));
    }
}
