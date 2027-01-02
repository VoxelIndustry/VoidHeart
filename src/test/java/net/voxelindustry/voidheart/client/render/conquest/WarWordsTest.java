package net.voxelindustry.voidheart.client.render.conquest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads.Front;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Chronicle;
import net.voxelindustry.voidheart.common.content.conquest.war.Footing;
import net.voxelindustry.voidheart.common.content.conquest.war.Hint;
import net.voxelindustry.voidheart.common.content.conquest.war.Lesson;
import net.voxelindustry.voidheart.common.content.conquest.war.Report;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.Undoing;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class WarWordsTest
{
    private static final String     KEY   = "voidheart.conquest.";
    private static final JsonObject WORDS = words();

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        EssenceRegistry.bootstrap();
    }

    private static JsonObject words()
    {
        try
        {
            return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        }
        catch (IOException missing)
        {
            throw new AssertionError(missing);
        }
    }

    private static List<WorldPlan> plans()
    {
        var plans = new ArrayList<WorldPlan>();
        for (var land : Land.values())
            for (var people : People.values())
                plans.add(WorldPlan.of(WorldSpec.of(land.ordinal() * 7L + people.ordinal(), WorldSize.MIDDLING, land, people)));
        return plans;
    }

    /** What it says in English, its keys gathered as it goes. */
    private static String said(Component text, Set<String> keys)
    {
        var said = new StringBuilder();
        if (text.getContents() instanceof TranslatableContents told)
        {
            assertThat(WORDS.has(told.getKey())).as(told.getKey()).isTrue();
            keys.add(told.getKey());
            String words = WORDS.get(told.getKey()).getAsString();
            assertThat(words.split("%s", -1)).as(told.getKey()).hasSize(told.getArgs().length + 1);
            for (var arg : told.getArgs())
                words = words.replaceFirst("%s", java.util.regex.Matcher.quoteReplacement(arg instanceof Component inner ? said(inner, keys) : arg.toString()));
            said.append(words);
        }
        else if (text.getContents() instanceof PlainTextContents plain)
            said.append(plain.text());
        for (var sibling : text.getSiblings())
            said.append(said(sibling, keys));
        return said.toString();
    }

    @Test
    void everythingThatCanBeToldHasItsWordsAndNoWordsGoUntold()
    {
        var keys = new HashSet<String>();
        for (var plan : plans())
        {
            reports(plan, keys);
            for (var alarm : Alarm.values())
                for (var outcome : War.Outcome.values())
                    said(WarWords.world(new WarSight(plan.spec(), 0, alarm, outcome, Storm.NONE, List.of(), List.of(), List.of(), Optional.empty())).text(), keys);
            for (var storm : Storm.values())
                for (var line : WarWords.front(new Front(1, 2, plan.spec(), 0.5F, Alarm.ROUSED, War.Outcome.FOUGHT, storm), false, true))
                    assertThat(said(line.text(), keys)).isNotBlank().doesNotContain("%");
            territories(plan, keys);
            accounts(plan, keys);
        }
        for (var aid : Aid.values())
        {
            for (int kept : new int[] { 0, aid.price })
                assertThat(WarWords.rite(aid, kept)).allSatisfy(line -> assertThat(said(line.text(), keys)).isNotBlank().doesNotContain("%"));
            for (var taking : Aid.Taking.values())
                said(WarWords.taking(aid, taking).text(), keys);
        }
        for (var stage : HaulSight.Stage.values())
            assertThat(said(WarWords.haul(new HaulSight(0, 1, stage, 0)).text(), keys)).isNotBlank().doesNotContain("%");
        for (boolean any : new boolean[] { false, true })
            assertThat(WarWords.adrift(any)).allSatisfy(line -> assertThat(said(line.text(), keys)).isNotBlank().doesNotContain("%"));
        for (int minutes = 0; minutes < 200; minutes++)
            said(WarWords.ago(minutes * 60), keys);

        var untold = new TreeSet<String>();
        for (var key : WORDS.keySet())
            if (key.startsWith(KEY) && !keys.contains(key))
                untold.add(key.substring(KEY.length()));
        var saidElsewhere = Set.of("title", "quiet", "lean.hint", "won", "lost", "pour.refused", "champion_out", "storm", "account", "haul", "haul.sure", "haul.desc",
                "haul.begun", "haul.done", "dark", "dark.lean", "last.says", "last.says_more", "fronts.drift", "fronts.strike", "of_world", "joined", "parted", "parted.stranger");
        untold.removeIf(key -> key.startsWith("side.") || key.startsWith("champion_down") || saidElsewhere.contains(key));
        assertThat(untold).isEmpty();
        assertThat(People.values()).allSatisfy(people -> assertThat(WORDS.has(KEY + "champion_down." + people.name().toLowerCase(Locale.ROOT))).isTrue());
    }

    private static void reports(WorldPlan plan, Set<String> keys)
    {
        for (var kind : Report.Kind.values())
            for (var territory : plan.territories())
                for (var undoing : Undoing.values())
                    for (int times = 1; times <= 5; times++)
                    {
                        var lesson = kind != Report.Kind.LEARNED && times > 4 ? null : Lesson.values()[(undoing.ordinal() + territory.index()) % Lesson.values().length];
                        // What stops shots undoes nobody by itself
                        if (kind != Report.Kind.LEARNED && lesson == Lesson.PAVISES)
                            continue;
                        var report = new Report(5, kind, territory.index(), territory.index() % 10, undoing, lesson,
                                Alarm.values()[undoing.ordinal() % Alarm.values().length], Aid.values()[undoing.ordinal() % Aid.values().length]);
                        assertThat(said(WarWords.report(plan, List.of(), new Chronicle.Entry(report, times)), keys)).matches("[A-Z].*\\.").doesNotContain("..", "%");
                    }
    }

    private static void accounts(WorldPlan plan, Set<String> keys)
    {
        for (var undoing : Undoing.values())
            for (var footing : Footing.values())
                for (var lesson : Lesson.values())
                    for (var hint : Hint.values())
                    {
                        if (undoing == Undoing.LEARNED && lesson == Lesson.PAVISES)
                            continue;
                        var undone = new Account.Undone(undoing, undoing == Undoing.GROUND ? Optional.of(footing) : Optional.empty(),
                                undoing == Undoing.LEARNED && hint != Hint.MIX ? Optional.of(lesson) : Optional.empty());
                        var account = new Account(Optional.of(undone), List.of(Lesson.values()).subList(lesson.ordinal(), Lesson.values().length),
                                Optional.of(new Account.Cut(hint.ordinal() % plan.size(), footing.ordinal() % 2 == 0)), Optional.of(hint));
                        assertThat(WarWords.account(plan, account)).hasSize(4)
                                .allSatisfy(line -> assertThat(said(line.text(), keys)).matches("[A-Z].*\\.").doesNotContain("..", "%"));
                    }
    }

    @Test
    void whatTheWorldLearnedIsListedInOneSentence()
    {
        var account = new Account(Optional.empty(), List.of(Lesson.FIRE, Lesson.PICKS, Lesson.NETS), Optional.empty(), Optional.empty());

        assertThat(WarWords.account(plans().getFirst(), account)).singleElement()
                .satisfies(line -> assertThat(said(line.text(), new HashSet<>())).isEqualTo("The world learned to use fire, picks and nets."));
    }

    @Test
    void aSquadGoesByTheNameItWasGivenOrElseByItsPlace()
    {
        var names = List.of("Ash Choir", "");
        var took = new Report(5, Report.Kind.TOOK, 1, 0, null, null, null);
        var other = new Report(5, Report.Kind.TOOK, 1, 1, null, null, null);

        assertThat(said(WarWords.report(plans().getFirst(), names, new Chronicle.Entry(took, 1)), new HashSet<>())).startsWith("Ash Choir took ");
        assertThat(said(WarWords.report(plans().getFirst(), names, new Chronicle.Entry(other, 1)), new HashSet<>())).startsWith("The second squad took ");
    }

    private static final List<String> FOES = List.of("levy", "bowman", "knight", "king", "packbeast", "brute", "eldest", "automaton", "gun", "engine", "acolyte",
            "templar", "saint", "giant", "oldest", "flier", "healer", "firebrand", "sorcerer");

    private static void territories(WorldPlan plan, Set<String> keys)
    {
        var chronicle = new Chronicle();
        chronicle.hear(List.of(new Report(60, Report.Kind.TOOK, 0, 0, null, null, null)));
        for (int look = 0; look < 40; look++)
        {
            var fields = new ArrayList<WarSight.Field>();
            for (var territory : plan.territories())
            {
                int bits = look * 13 + territory.index() * 5;
                fields.add(new WarSight.Field(look % 11 / 10F, (bits & 1) == 0, (bits & 2) == 0, (bits & 4) == 0, (bits & 8) == 0, (bits & 16) == 0, (bits & 32) == 0,
                        bits % 3 == 0 ? Optional.empty() : Optional.of(new WarSight.Rite(Aid.values()[look % Aid.values().length], bits % 2 * Aid.REST))));
            }
            var hosts = new ArrayList<WarSight.Host>();
            for (int squad = 0; squad < 7; squad++)
                hosts.add(host(squad, Optional.of(new WarSight.Sent(squad, Role.values()[(squad + look) % Role.values().length])), false, squad / 6,
                        new WarSight.Bodies("large_metal", 2, 4), new WarSight.Bodies("small_flesh", 1, 9)));
            hosts.add(host(20, Optional.empty(), true, 0, new WarSight.Bodies("king", 2, 1)));
            hosts.add(host(21, Optional.empty(), false, 1, new WarSight.Bodies(FOES.get(look % FOES.size()), 1, 1 + look * look),
                    new WarSight.Bodies(FOES.get((look + 1) % FOES.size()), 1, 1)));
            hosts.add(host(22, Optional.empty(), false, 2, new WarSight.Bodies("levy", 1, 2)));
            var sight = new WarSight(plan.spec(), 400, Alarm.ROUSED, War.Outcome.FOUGHT, look % 2 == 0 ? Storm.NONE : Storm.COMES, fields, hosts, List.of("", "Ash Choir"), Optional.empty());
            for (var territory : plan.territories())
                for (var line : WarWords.territory(plan, sight, chronicle, territory.index()))
                    assertThat(said(line.text(), keys)).isNotBlank().doesNotContain("%");
        }
    }

    private static WarSight.Host host(int id, Optional<WarSight.Sent> sent, boolean champion, int at, WarSight.Bodies... bodies)
    {
        return new WarSight.Host(id, sent, champion, true, at, at, WarSight.NOWHERE, 0, 0, List.of(bodies));
    }

    @Test
    void theCompassFollowsTheMap()
    {
        for (var plan : plans())
        {
            var seen = new HashSet<String>();
            var northmost = plan.territories().getFirst();
            for (var territory : plan.territories())
            {
                seen.add(WarWords.compass(plan, territory.index()));
                if (territory.z() < northmost.z())
                    northmost = territory;
            }
            assertThat(seen).as(plan.spec().toString()).contains("middle").hasSizeGreaterThanOrEqualTo(7);
            assertThat(WarWords.compass(plan, northmost.index())).startsWith("north");
        }
    }

    /** Whoever looks at a mist is told only that it is one, never what stands in it. */
    @Test
    void underTheMistNothingIsTold()
    {
        var plan = plans().getFirst();
        var fields = plan.territories().stream().map(territory -> new WarSight.Field(0, false, false, false, false, false, false, Optional.empty())).toList();
        var lines = WarWords.territory(plan, new WarSight(plan.spec(), 5, Alarm.UNAWARE, War.Outcome.FOUGHT, Storm.NONE, fields, List.of(), List.of(), Optional.empty()), new Chronicle(), 1);
        assertThat(lines).hasSize(3);
        assertThat(said(lines.get(1).text(), new HashSet<>())).isEqualTo("Under the mist, nobody has seen it yet");
    }
}
