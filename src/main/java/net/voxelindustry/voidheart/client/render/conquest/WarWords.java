package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Alarm;
import net.voxelindustry.voidheart.common.content.conquest.war.Chronicle;
import net.voxelindustry.voidheart.common.content.conquest.war.Footing;
import net.voxelindustry.voidheart.common.content.conquest.war.Lesson;
import net.voxelindustry.voidheart.common.content.conquest.war.Report;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.Undoing;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads.Front;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a war's table tells in words: a territory's lines and the chronicle's. The world's own are told in words, never counted. */
public final class WarWords
{
    /** What a line is to the army, which its colour follows. */
    public enum Tone
    {
        NAME(ResearchScreen.KNOWN_COLOR),
        PLAIN(ResearchScreen.TEXT_COLOR),
        FAINT(ResearchScreen.MUTED_COLOR),
        GAIN(ResearchScreen.KNOWN_COLOR),
        STIR(ResearchScreen.ACTIVE_COLOR),
        LOSS(ResearchScreen.LACK_COLOR);

        public final int color;

        Tone(int color)
        {
            this.color = color;
        }
    }

    /** @param territory the one it tells of, where a line of the whole world's does */
    public record Line(Component text, Tone tone, int territory)
    {
        private Line(Component text, Tone tone)
        {
            this(text, tone, WorldPlan.OUTSIDE);
        }
    }

    private static final String   KEY           = "voidheart.conquest.";
    private static final String[] COMPASS       = { "north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west" };
    /** How far from the middle of the land still is its middle, in shares of the way to its edge. */
    private static final double   MIDDLE        = 0.3;
    private static final int      NAMED_SQUADS  = 8;
    private static final int      SQUADS_TOLD   = 4;
    private static final int      REPORTS_TOLD  = 3;
    private static final int      KINDS_TOLD    = 2;
    private static final int[]    CROWDS        = { 3, 10, 25, 60 };
    private static final int      MINUTE        = 60;

    private WarWords()
    {
    }

    static String compass(WorldPlan plan, int territory)
    {
        double middleX = 0;
        double middleZ = 0;
        double cells = 0;
        for (var one : plan.territories())
        {
            middleX += one.x() * one.cells();
            middleZ += one.z() * one.cells();
            cells += one.cells();
        }
        var at = plan.territory(territory);
        double east = at.x() - middleX / cells;
        double south = at.z() - middleZ / cells;
        if (Math.hypot(east, south) < MIDDLE * Math.sqrt(cells / Math.PI))
            return "middle";
        return COMPASS[Math.floorMod((int) Math.round(Math.atan2(east, -south) / (Math.PI / 4)), COMPASS.length)];
    }

    private static String kind(WorldPlan plan, int territory)
    {
        var at = plan.territory(territory);
        if (territory == plan.landing())
            return "landing";
        return at.site() == Site.NONE ? key(at.ground()) : key(at.site()) + "." + key(plan.spec().people());
    }

    private static Component named(String as, WorldPlan plan, int territory)
    {
        String key = KEY + as + kind(plan, territory);
        return territory == plan.landing() ? Component.translatable(key)
                : Component.translatable(key, Component.translatable(KEY + "where." + compass(plan, territory)));
    }

    /** As a heading, "A town in the east". */
    static Component title(WorldPlan plan, int territory)
    {
        return named("title.", plan, territory);
    }

    /** Within a sentence, "the town in the east". */
    static Component place(WorldPlan plan, int territory)
    {
        return named("place.", plan, territory);
    }

    private static Component squad(int score, List<String> names)
    {
        if (score >= 0 && score < names.size() && !names.get(score).isBlank())
            return Component.literal(names.get(score));
        return Component.translatable(KEY + "squad." + (score < NAMED_SQUADS ? score + 1 : "other"));
    }

    /** All there is to tell of a territory. */
    public static List<Line> territory(WorldPlan plan, WarSight sight, Chronicle chronicle, int territory)
    {
        var lines = new ArrayList<Line>();
        var field = sight.fields().get(territory);
        lines.add(new Line(title(plan, territory), Tone.NAME));
        if (field.fought())
            lines.add(line(Tone.STIR, "state.fought"));
        lines.add(standing(field));
        if (territory == plan.landing() && sight.storm() != Storm.NONE)
            lines.add(line(Tone.LOSS, "state.stormed"));
        if (field.held() && sight.hosts().stream().anyMatch(host -> host.champion() && host.at() == territory && !host.marching()))
            lines.add(line(Tone.LOSS, "state.daylit"));
        field.rite().ifPresent(rite -> lines.add(rite.left() > 0 ? line(Tone.STIR, "rite." + key(rite.aid())) : line(Tone.FAINT, "rite.rests")));
        if (field.walled())
            lines.add(line(Tone.PLAIN, "ground.walls"));
        lines.add(line(Tone.FAINT, "ground." + key(plan.territory(territory).ground())));
        garrison(sight, territory, lines);
        chronicle.entries().stream().filter(entry -> entry.report().territory() == territory && settles(entry.report().kind())).limit(REPORTS_TOLD)
                .forEach(entry -> lines.add(new Line(Component.translatable(KEY + "told", ago(sight.second() - entry.report().second()), report(plan, sight.names(), entry)),
                        tone(entry.report().kind()))));
        return lines;
    }

    private static Line standing(WarSight.Field field)
    {
        if (field.held() && !field.joined())
            return line(Tone.LOSS, "state.cut_off");
        if (field.held())
            return field.steeped() >= 1 ? line(Tone.GAIN, "state.steeped")
                    : line(Tone.GAIN, field.steeped() < 1 / 3F ? "state.steeping.0" : field.steeped() < 2 / 3F ? "state.steeping.1" : "state.steeping.2");
        if (!field.seen() && !field.fought())
            return line(Tone.FAINT, "state.unseen");
        if (field.razed())
            return line(Tone.GAIN, "state.razed");
        return line(Tone.PLAIN, field.steeped() > 0 ? "state.lost" : "state.theirs");
    }

    private static void garrison(WarSight sight, int territory, List<Line> lines)
    {
        int squads = 0;
        var theirs = new HashMap<String, Integer>();
        for (var host : sight.hosts())
        {
            if (host.at() != territory)
                continue;
            if (host.sent().isPresent())
            {
                if (++squads > SQUADS_TOLD)
                    continue;
                var sent = host.sent().get();
                lines.add(new Line(Component.translatable(KEY + "sent." + key(sent.role()), squad(sent.score(), sight.names()), bodies(host)), Tone.GAIN));
            }
            else if (host.champion())
                lines.add(line(Tone.STIR, "champion_here." + key(sight.spec().people())));
            else
                for (var bodies : host.bodies())
                    theirs.merge(bodies.kind(), bodies.count(), Integer::sum);
        }
        if (squads > SQUADS_TOLD)
            lines.add(line(Tone.GAIN, "sent.more"));
        if (!theirs.isEmpty())
            lines.add(new Line(crowd(theirs), Tone.PLAIN));
    }

    private static Component bodies(WarSight.Host squad)
    {
        MutableComponent told = null;
        for (var bodies : squad.bodies())
        {
            int cut = bodies.kind().indexOf('_');
            var size = Component.translatable("voidheart.abomination.size." + bodies.kind().substring(0, cut));
            var one = Component.translatable(KEY + "bodies", bodies.count(), size, form(bodies.kind().substring(cut + 1)));
            told = told == null ? one : told.append(", ").append(one);
        }
        return told == null ? Component.empty() : told;
    }

    private static Component form(String name)
    {
        var form = FrameForm.byId(name.indexOf(':') < 0 ? Identifier.fromNamespaceAndPath(MODID, name) : Identifier.parse(name));
        return form == null ? Component.literal(name) : Component.translatable(form.translationKey());
    }

    private static Component crowd(HashMap<String, Integer> kinds)
    {
        int count = kinds.values().stream().mapToInt(Integer::intValue).sum();
        int size = 0;
        while (size < CROWDS.length && count > CROWDS[size])
            size++;
        var most = kinds.entrySet().stream().sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(kind -> -kind.getValue())
                .thenComparing(Map.Entry::getKey)).limit(KINDS_TOLD).map(kind -> Component.translatable(KEY + "foe." + kind.getKey())).toList();
        return Component.translatable(KEY + "crowd." + size, most.size() == 1 ? most.getFirst()
                : Component.translatable(KEY + "and", most.get(0), most.get(1)));
    }

    /** Whether it says something of how a place came to be as it is. */
    private static boolean settles(Report.Kind kind)
    {
        return placed(kind) && kind != Report.Kind.LANDED && kind != Report.Kind.STEEPED;
    }

    /** Whether it is told of a place, rather than of the whole world. */
    public static boolean placed(Report.Kind kind)
    {
        return switch (kind)
        {
            case ALARM, LEARNED, CHAMPION_ROSE, WON -> false;
            default -> true;
        };
    }

    public static Tone tone(Report.Kind kind)
    {
        return switch (kind)
        {
            case LANDED, STEEPED -> Tone.FAINT;
            case CAST -> Tone.PLAIN;
            case TOOK, RAZED, CHAMPION_FELL, STORM_HELD, WON -> Tone.GAIN;
            case ALARM, LEARNED, CHAMPION_ROSE -> Tone.STIR;
            case LOST, FELL_BACK, BROKE, LANDING_FELL -> Tone.LOSS;
        };
    }

    /** One entry of the chronicle: what happened, then what undid the squad it tells of. */
    public static Component report(WorldPlan plan, List<String> names, Chronicle.Entry entry)
    {
        var report = entry.report();
        var squad = squad(report.score(), names);
        String kind = KEY + "report." + key(report.kind());
        return switch (report.kind())
        {
            case LANDED -> times(Component.translatable(kind, squad), entry.times());
            case TOOK, RAZED -> Component.translatable(kind, squad, place(plan, report.territory()));
            case LOST -> Component.translatable(kind, place(plan, report.territory()));
            case STEEPED -> Component.translatable(lit(plan.territory(report.territory()).site()) ? kind + ".city" : kind, place(plan, report.territory()));
            case CHAMPION_FELL -> Component.translatable(kind + "." + key(plan.spec().people()), place(plan, report.territory()));
            case CHAMPION_ROSE -> Component.translatable(kind + "." + key(plan.spec().people()));
            case ALARM -> Component.translatable(kind + "." + key(report.alarm() == null ? Alarm.ROUSED : report.alarm()));
            case LEARNED -> Component.translatable(kind + "." + key(report.lesson()));
            case LANDING_FELL, STORM_HELD, WON -> Component.translatable(kind);
            case CAST -> Component.translatable(kind + "." + key(report.aid()), place(plan, report.territory()));
            case FELL_BACK, BROKE ->
            {
                var undoing = report.undoing();
                var told = Component.translatable(undoing == Undoing.WALLS ? kind + ".walls" : kind, squad, place(plan, report.territory()));
                yield Component.translatable(KEY + "because", times(told, entry.times()), undoing(plan, report));
            }
        };
    }

    /** Whether enough people lived there for its lamps to be seen from afar. */
    private static boolean lit(Site site)
    {
        return site == Site.CITY || site == Site.CAPITAL;
    }

    private static Component times(Component told, int times)
    {
        return Component.translatable(KEY + "times." + (times <= 1 ? "once" : times <= 3 ? times : "many"), told);
    }

    private static Component undoing(WorldPlan plan, Report report)
    {
        String key = KEY + "undoing." + key(report.undoing());
        if (report.undoing() == Undoing.GROUND)
            key += "." + key(Footing.of(plan.spec().land(), plan.territory(report.territory()).ground()));
        else if (report.undoing() == Undoing.LEARNED && report.lesson() != null)
            key += "." + key(report.lesson());
        return Component.translatable(key);
    }

    /** A war's last account: what undid its squads, what its world learned, where its way back was cut, and what might have helped. */
    public static List<Line> account(WorldPlan plan, Account account)
    {
        var lines = new ArrayList<Line>();
        account.undone().ifPresent(undone -> lines.add(new Line(Component.translatable(KEY + "account.undone", Component.translatable(KEY + "account.by."
                + key(undone.undoing()) + undone.footing().map(footing -> "." + key(footing)).orElse("") + undone.lesson().map(lesson -> "." + key(lesson)).orElse(""))),
                Tone.LOSS)));
        account.cut().ifPresent(cut -> lines.add(new Line(Component.translatable(KEY + (cut.deep() ? "account.cut.deep" : "account.cut"), place(plan, cut.territory())),
                Tone.LOSS, cut.territory())));
        if (!account.learned().isEmpty())
            lines.add(new Line(Component.translatable(KEY + "account.learned", listed(account.learned())), Tone.STIR));
        account.hint().ifPresent(hint -> lines.add(line(Tone.PLAIN, "account.hint." + key(hint))));
        return lines;
    }

    private static Component listed(List<Lesson> lessons)
    {
        var names = lessons.stream().map(lesson -> Component.translatable(KEY + "account.lesson." + key(lesson))).toList();
        if (names.size() == 1)
            return names.getFirst();
        return Component.translatable(KEY + "and", ComponentUtils.formatList(names.subList(0, names.size() - 1), Component.literal(", ")), names.getLast());
    }

    /** A war in short: its world, and what that makes of it or how far its hauling is. */
    public static List<Line> war(WarSight sight)
    {
        return List.of(new Line(name(sight.spec()), Tone.NAME), world(sight));
    }

    public static List<Line> adrift(boolean any)
    {
        return List.of(line(Tone.FAINT, any ? "adrift" : "adrift.none"));
    }

    /** Of a table whose lights have gone out. */
    public static List<Line> dark()
    {
        return List.of(line(Tone.FAINT, "dark"), new Line(Component.translatable(KEY + "dark.lean", Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage()), Tone.GAIN));
    }

    /** What the world as a whole makes of it, or how it ended. */
    public static Line world(WarSight sight)
    {
        return world(sight.outcome(), sight.alarm());
    }

    public static Line world(War.Outcome outcome, Alarm alarm)
    {
        return switch (outcome)
        {
            case WON -> line(Tone.GAIN, "report.won");
            case LOST -> line(Tone.LOSS, "report.landing_fell");
            case FOUGHT -> line(alarm == Alarm.UNAWARE ? Tone.FAINT : Tone.STIR, "alarm." + key(alarm));
        };
    }

    /** A war another is shown instead of, and how to turn to it. */
    public static List<Line> front(Front front, boolean shown, boolean yours)
    {
        var lines = new ArrayList<Line>();
        lines.add(new Line(name(front.spec()), Tone.NAME));
        lines.add(world(front.outcome(), front.alarm()));
        if (front.storm() != Storm.NONE && front.outcome() == War.Outcome.FOUGHT)
            lines.add(line(Tone.LOSS, "fronts.storm"));
        if (!shown && yours)
            lines.add(line(Tone.FAINT, "fronts.turn"));
        return lines;
    }

    /** A world, by its land and whoever holds it. */
    public static Component name(WorldSpec world)
    {
        return land(world).append(", ").append(Component.translatable("voidheart.adrift.people." + key(world.people())));
    }

    public static MutableComponent land(WorldSpec world)
    {
        return Component.translatable("voidheart.adrift.land." + key(world.land()));
    }

    /** How far along the hauling of a world that is taken is. */
    public static Line haul(HaulSight haul)
    {
        var tone = switch (haul.stage())
        {
            case ASKS, GONE -> Tone.FAINT;
            case READY -> Tone.GAIN;
            case PAYS, PULLS -> Tone.STIR;
            case FULL, SNAGGED -> Tone.LOSS;
        };
        return line(tone, "haul." + key(haul.stage()));
    }

    /** What a rite does to a land, what is kept for it and, where that isn't enough, how to bring more. */
    public static List<Line> rite(Aid aid, int kept)
    {
        var essence = Component.translatable(aid.essence().translationKey());
        var lines = new ArrayList<Line>();
        lines.add(new Line(essence, Tone.NAME));
        lines.add(line(Tone.PLAIN, "aid." + key(aid)));
        lines.add(new Line(Component.translatable(KEY + "aid.kept", grouped(kept), grouped(aid.price)), kept >= aid.price ? Tone.GAIN : Tone.LOSS));
        lines.add(kept >= aid.price ? line(Tone.FAINT, "aid.pick") : new Line(Component.translatable(KEY + "aid.bring", essence), Tone.FAINT));
        return lines;
    }

    private static String grouped(int amount)
    {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    /** Whether the land pointed at takes the rite in hand, or why it doesn't. */
    public static Line taking(Aid aid, Aid.Taking taking)
    {
        return switch (taking)
        {
            case TAKES -> new Line(Component.translatable(KEY + "aid.takes", Component.translatable(aid.essence().translationKey())), Tone.GAIN);
            case RESTS, UNKNOWN, OVER -> line(Tone.LOSS, "aid." + key(taking));
        };
    }

    public static Component ago(int seconds)
    {
        int minutes = seconds / MINUTE;
        if (minutes < 1)
            return Component.translatable(KEY + "ago.now");
        if (minutes < 5)
            return Component.translatable(KEY + "ago.few");
        if (minutes < MINUTE)
            return Component.translatable(KEY + "ago.minutes", minutes < 15 ? minutes / 5 * 5 : minutes / 15 * 15);
        return minutes < 2 * MINUTE ? Component.translatable(KEY + "ago.hour") : Component.translatable(KEY + "ago.hours", minutes / MINUTE);
    }

    private static Line line(Tone tone, String key)
    {
        return new Line(Component.translatable(KEY + key), tone);
    }

    private static String key(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
