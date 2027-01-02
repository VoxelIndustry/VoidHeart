package net.voxelindustry.voidheart.common.content.conquest.war;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineBalance;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** What a won war costs and what it pays, by size and land. Run with {@code CONQUEST_SWEEP=true}, the report goes to build/conquest-preview/bill.txt. */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class BillSweep
{
    private static final Path TABLES = Path.of("src/main/resources/data/voidheart/loot_table/conquest");

    @Test
    void sweep() throws IOException
    {
        var report = new StringBuilder();
        var armies = Army.made().stream().filter(army -> Set.of("combined", "armed host", "siege train", "raiders").contains(army.name())).toList();
        for (var size : WorldSize.values())
        {
            var won = ConquestSweep.fight(armies, ConquestSweep.worlds(size, 1)).stream().filter(fought -> fought.war().outcome() == War.Outcome.WON).toList();
            report.append(String.format("%n== %s, %d won in %.1f h: %.0f squads, %.0f k essence in bodies, %.0f k Offering, %.1f M of land, %d k Contravoid, for %d Firstlight%n", size, won.size(),
                    won.stream().mapToInt(fought -> fought.war().second()).average().orElse(0) / 3600,
                    won.stream().mapToLong(BillSweep::squads).average().orElse(0), won.stream().mapToDouble(BillSweep::bodies).average().orElse(0) / 1000,
                    won.stream().mapToLong(BillSweep::squads).average().orElse(0) * MusterBalance.OFFERING / 1000,
                    won.stream().mapToDouble(fought -> fought.war().essenceDrunk()).average().orElse(0) / 1e6, HaulBalance.asks(size) / 1000, HaulBalance.gives(size) + 2));
            report.append("  sites: ").append(told(sites(won.getFirst()))).append(System.lineSeparator());
            var ofSites = new TreeMap<String, Double>();
            for (var site : Site.values())
                if (site != Site.NONE)
                    means("site/" + site.name().toLowerCase()).forEach((item, mean) -> ofSites.merge(item, mean * GateBalance.PAYS * sites(won.getFirst()).getOrDefault(site.name(), 0D), Double::sum));
            report.append("  any: ").append(told(ofSites)).append(System.lineSeparator());
            for (var land : Land.values())
            {
                var paid = new TreeMap<String, Double>();
                means("land/" + land.name().toLowerCase()).forEach((item, mean) -> paid.put(item, mean * GateBalance.PAYS * size.territories));
                report.append("  ").append(land).append(": ").append(told(paid)).append(System.lineSeparator());
            }
        }
        var file = Path.of("build/conquest-preview/bill.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }

    private static Map<String, Double> sites(ConquestSweep.Fought fought)
    {
        return fought.war().plan().territories().stream().collect(Collectors.groupingBy(territory -> territory.site().name(), TreeMap::new, Collectors.summingDouble(any -> 1)));
    }

    private static String told(Map<String, Double> counts)
    {
        return counts.entrySet().stream().map(entry -> String.format("%.0f %s", entry.getValue(), entry.getKey())).collect(Collectors.joining(", "));
    }

    private static long squads(ConquestSweep.Fought fought)
    {
        return fought.war().chronicle().stream().filter(line -> line.kind() == Report.Kind.LANDED).count();
    }

    private static double bodies(ConquestSweep.Fought fought)
    {
        long squads = squads(fought);
        var scores = fought.army().scores();
        double essence = 0;
        for (int squad = 0; squad < squads; squad++)
            essence += scores.get(squad % scores.size()).bodies().stream().mapToInt(BillSweep::essence).sum();
        return essence;
    }

    private static int essence(AbominationDesign body)
    {
        return List.of(Station.PRESS, Station.VAT, Station.KILN).stream().mapToInt(station -> LineBalance.essence(station, body.size())).sum()
                + LineBalance.essence(Station.ARMS, body.size()) * body.parts().size();
    }

    /** What a table pays at once, on the mean. */
    private static Map<String, Double> means(String table) throws IOException
    {
        var means = new TreeMap<String, Double>();
        for (var pool : JsonParser.parseString(Files.readString(TABLES.resolve(table + ".json"))).getAsJsonObject().getAsJsonArray("pools"))
        {
            var entries = pool.getAsJsonObject().getAsJsonArray("entries");
            double rolls = pool.getAsJsonObject().get("rolls").getAsDouble(), all = 0;
            for (var entry : entries)
                all += weight(entry.getAsJsonObject());
            for (var entry : entries)
                if (entry.getAsJsonObject().has("name"))
                    means.merge(entry.getAsJsonObject().get("name").getAsString().split(":")[1], rolls * weight(entry.getAsJsonObject()) / all * count(entry.getAsJsonObject()), Double::sum);
        }
        return means;
    }

    private static double weight(JsonObject entry)
    {
        return entry.has("weight") ? entry.get("weight").getAsInt() : 1;
    }

    private static double count(JsonObject entry)
    {
        var modifier = entry.get("modifier");
        if (modifier == null || !modifier.isJsonObject() || !modifier.getAsJsonObject().has("count"))
            return 1;
        var count = modifier.getAsJsonObject().get("count");
        return count.isJsonObject() ? (count.getAsJsonObject().get("min").getAsDouble() + count.getAsJsonObject().get("max").getAsDouble()) / 2 : count.getAsDouble();
    }
}
