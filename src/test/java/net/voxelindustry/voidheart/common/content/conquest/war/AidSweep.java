package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/** What each rite is worth, poured by somebody with fair judgement as often as they can pay for one. Run with {@code CONQUEST_SWEEP=true}. */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class AidSweep
{
    private static final int LONGEST = 6 * 3600;

    /** @param every seconds it takes them to have another ready */
    record Patron(String name, Set<Aid> rites, int every)
    {
    }

    static final class Tally
    {
        War war;
        final Map<Aid, Integer> poured = new EnumMap<>(Aid.class);
        final List<Integer> storms = new ArrayList<>();
        final List<Integer> warned = new ArrayList<>();
        int    rose, slain;
    }

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        var patrons = new ArrayList<Patron>();
        patrons.add(new Patron("none", Set.of(), 600));
        for (var aid : Aid.values())
            patrons.add(new Patron(aid.name().toLowerCase(), Set.of(aid), 600));
        patrons.add(new Patron("all, 20 min", Set.of(Aid.values()), 1200));
        patrons.add(new Patron("all, 10 min", Set.of(Aid.values()), 600));
        patrons.add(new Patron("all, 3 min", Set.of(Aid.values()), 180));
        var armies = Army.made().stream().filter(army -> Set.of("combined", "armed host", "siege train", "raiders", "kites", "ghosts").contains(army.name())).toList();
        for (var size : List.of(WorldSize.SMALL, WorldSize.MIDDLING, WorldSize.GRAND))
        {
            var worlds = ConquestSweep.worlds(size, size == WorldSize.MIDDLING ? 2 : 1);
            report.append(String.format("%n== %s%n%-14s %6s %6s %6s |", size, "", "won", "lost", "rites"));
            armies.forEach(army -> report.append(String.format(" %11s", army.name())));
            report.append(String.format(" | storms/war lasting warned | champion rose slain%n"));
            for (var patron : patrons)
            {
                var tallies = IntStream.range(0, armies.size() * worlds.size()).parallel()
                        .mapToObj(index -> wage(armies.get(index / worlds.size()), worlds.get(index % worlds.size()), patron)).toList();
                report.append(String.format("%-14s %5.0f%% %5.0f%% %6.1f |", patron.name, 100 * share(tallies, War.Outcome.WON), 100 * share(tallies, War.Outcome.LOST),
                        tallies.stream().mapToInt(tally -> tally.poured.values().stream().mapToInt(count -> count).sum()).average().orElse(0)));
                for (int army = 0; army < armies.size(); army++)
                    report.append(String.format(" %10.0f%%", 100 * share(tallies.subList(army * worlds.size(), (army + 1) * worlds.size()), War.Outcome.WON)));
                report.append(String.format(" | %5.1f %6.0f s %5.0f s | %5.0f%% %5.0f%%%n",
                        tallies.stream().mapToInt(tally -> tally.storms.size()).average().orElse(0),
                        tallies.stream().flatMap(tally -> tally.storms.stream()).mapToInt(time -> time).average().orElse(0),
                        tallies.stream().flatMap(tally -> tally.warned.stream()).mapToInt(time -> time).average().orElse(0),
                        100.0 * tallies.stream().mapToInt(tally -> tally.rose).sum() / tallies.size(), 100.0 * tallies.stream().mapToInt(tally -> tally.slain).sum() / tallies.size()));
                if (patron.rites.size() > 1)
                {
                    var counted = new EnumMap<Aid, Integer>(Aid.class);
                    tallies.forEach(tally -> tally.poured.forEach((aid, count) -> counted.merge(aid, count, Integer::sum)));
                    report.append("               ").append(counted).append(System.lineSeparator());
                }
            }
        }
        var file = Path.of("build/conquest-preview/aid.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
    }

    private static double share(List<Tally> tallies, War.Outcome outcome)
    {
        return tallies.stream().filter(tally -> tally.war.outcome() == outcome).count() / (double) tallies.size();
    }

    private static Tally wage(Army army, WorldPlan plan, Patron patron)
    {
        var tally = new Tally();
        int[] ready = { 0 };
        int[] storm = { 0, -1 };
        tally.war = army.wage(plan, plan.spec().seed(), LONGEST, war ->
        {
            int landing = plan.landing();
            boolean fought = war.fighting(landing);
            boolean coming = war.world.stream().anyMatch(host -> host.bound == landing || host.dest == landing && !host.posted);
            if (coming && storm[1] < 0)
                storm[1] = war.second();
            if (fought)
            {
                if (storm[0] == 0 && storm[1] >= 0)
                    tally.warned.add(war.second() - storm[1]);
                storm[0]++;
            }
            else if (storm[0] > 0)
            {
                tally.storms.add(storm[0]);
                storm[0] = 0;
                storm[1] = -1;
            }
            ready[0] = Math.min(ready[0] + 1, patron.every * 2);
            if (war.second() % 5 != 0 || ready[0] < patron.every || patron.rites.isEmpty())
                return;
            if (cast(war, patron.rites, tally))
                ready[0] -= patron.every;
        });
        tally.rose = tally.war.championRose ? 1 : 0;
        tally.slain = tally.war.chronicle().stream().anyMatch(line -> line.kind() == Report.Kind.CHAMPION_FELL) ? 1 : 0;
        return tally;
    }

    @Test
    void storms()
    {
        var out = new StringBuilder();
        var armies = Army.made().stream().filter(army -> Set.of("combined", "armed host", "siege train", "raiders", "kites", "ghosts").contains(army.name())).toList();
        for (var size : WorldSize.values())
        {
            var worlds = ConquestSweep.worlds(size, 1);
            var lives = new ArrayList<double[]>();
            var horns = new ArrayList<double[]>();
            var arrivals = new ArrayList<double[]>();
            var falls = new ArrayList<double[]>();
            IntStream.range(0, armies.size() * worlds.size()).forEach(index ->
            {
                var plan = worlds.get(index % worlds.size());
                int landing = plan.landing();
                double[] life = { -1, 0, 0, 0, 0, 0 };
                int[] horn = { 0, 0, 0 };
                var war = armies.get(index / worlds.size()).wage(plan, plan.spec().seed(), LONGEST, now ->
                {
                    var champion = now.world.stream().filter(host -> host.champion).findFirst().orElse(null);
                    if (champion != null)
                    {
                        if (life[0] < 0)
                        {
                            life[0] = now.second();
                            life[2] = now.heldShare();
                        }
                        life[1] = now.second() - life[0];
                        life[3] = now.heldShare();
                        life[4] = Math.max(life[4], champion.at == landing ? 1 : 0);
                        life[5] += now.fighting(champion.at) && !champion.marching() ? 1 : 0;
                    }
                    if (now.warnings() > horn[0])
                    {
                        horn[0] = now.warnings();
                        horn[1] = now.second();
                        horn[2] = now.storm() == Storm.COMES ? 1 : 0;
                    }
                    if (horn[2] == 1 && now.storm() != Storm.COMES)
                    {
                        horn[2] = 0;
                        if (now.storm() == Storm.BREAKS)
                            arrivals.add(new double[] { now.second() - horn[1] });
                    }
                });
                horns.add(new double[] { war.warnings() });
                if (life[0] >= 0)
                    lives.add(new double[] { life[0], life[1], life[2], life[3], life[4], life[5], war.outcome() == War.Outcome.WON ? 1 : 0,
                            war.outcome() == War.Outcome.LOST ? 1 : 0 });
                if (war.outcome() == War.Outcome.LOST)
                    falls.add(new double[] { war.second() - horn[1], war.second(), war.warnings() });
            });
            out.append(String.format("%s: %d wars, %.1f horns a war, each %.0f s before they arrive and %.0f s before the landing falls, wars lost at %.0f s after %.1f horns%n", size,
                    horns.size(), mean(horns, 0), mean(arrivals, 0), mean(falls, 0), mean(falls, 1), mean(falls, 2)));
            out.append(String.format("  champion: %d rose at %.0f s, lived %.0f s, held %.2f to %.2f, reached landing %.2f, fought %.0f s, then won %.2f lost %.2f%n", lives.size(),
                    mean(lives, 0), mean(lives, 1), mean(lives, 2), mean(lives, 3), mean(lives, 4), mean(lives, 5), mean(lives, 6), mean(lives, 7)));
        }
        System.out.println(out);
        try
        {
            Files.writeString(Path.of("build/conquest-preview/storms.txt"), out);
        }
        catch (IOException failed)
        {
            throw new IllegalStateException(failed);
        }
    }

    private static double mean(List<double[]> rows, int column)
    {
        return rows.stream().mapToDouble(row -> row[column]).average().orElse(0);
    }

    /** Pours the rite worth the most where it is, if any is worth its price. */
    private static boolean cast(War war, Set<Aid> rites, Tally tally)
    {
        Aid best = null;
        int where = -1;
        double most = 1;
        for (var front : war.fronts)
        {
            int at = front.land.index();
            if (war.taking(at) != Aid.Taking.TAKES)
                continue;
            for (var aid : rites)
            {
                double worth = worth(war, front, aid) * (at == war.plan.landing() ? 2.5 : 1);
                if (worth > most)
                {
                    most = worth;
                    best = aid;
                    where = at;
                }
            }
        }
        if (best == null || !war.cast(best, where))
            return false;
        tally.poured.merge(best, 1, Integer::sum);
        return true;
    }

    private static double worth(War war, Front front, Aid aid)
    {
        int at = front.land.index();
        double ours = War.strength(war.standing(war.army, at));
        double theirs = War.strength(war.standing(war.world, at));
        boolean fought = war.fighting(at);
        double unit = 300;
        double coming = 0;
        for (var squad : war.army)
            if (squad.aim == at && !squad.broken)
                coming += squad.strength();
        double hosts = 0;
        for (var host : war.world)
            if (!host.posted && (host.aim == at || host.bound == at))
                hosts += host.strength();
        return switch (aid)
        {
            case FIERY -> front.held && !fought || theirs == 0 ? 0 : (coming > 0 || fought ? 1 : 0) * (theirs * 0.4 / unit + front.walls / 900);
            case STILLNESS -> !front.held || hosts <= ours && !(fought && theirs > ours) ? 0 : (hosts + theirs - ours) / unit;
            case SUFFERING -> !fought ? 0 : theirs * 0.8 / unit;
            case OFFERING ->
            {
                double lost = 0;
                for (var squad : war.standing(war.army, at))
                    for (var rank : squad.ranks)
                        lost += (rank.mustered * rank.troop.health() - rank.pool) / Math.max(1, squad.health()) * squad.strength();
                yield lost * (fought ? 0.8 : 0.5) / unit;
            }
            case VOID -> !front.held ? 0 : hosts > ours ? (hosts - ours) * 0.8 / unit : coming(war, front) / unit * 0.6;
            case CONTRAVOID -> !fought || theirs < ours * 1.5 ? 0 : (theirs - ours) * 0.8 / unit - (front.held ? front.steeped / front.thirst : 0);
        };
    }

    private static double coming(War war, Front front)
    {
        double ready = 0;
        for (var squad : war.standing(war.army, front.land.index()))
            if (squad.aim != Squad.NOWHERE)
                ready += squad.strength();
        return ready;
    }
}
