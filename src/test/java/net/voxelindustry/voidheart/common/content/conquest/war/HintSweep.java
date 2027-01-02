package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * Whether doing what a lost war's hint says helps in that very war, beside every other change. Run with {@code CONQUEST_SWEEP=true}, it writes how many of each
 * hint's wars a change wins and by how many hundredths it steeps more, what the hint itself says marked with a star.
 */
@EnabledIfEnvironmentVariable(named = "CONQUEST_SWEEP", matches = "true")
class HintSweep
{
    private static final int LONGEST = 5 * 3600, SAMPLE = 50;

    private record Lost(Army army, WorldPlan plan, War war, Hint hint)
    {
    }

    /** Which changes do as a hint says. */
    private static List<String> said(Hint hint)
    {
        return switch (hint)
        {
            case TAKERS -> List.of("vanguard", "siege", "kites");
            case GARRISON -> List.of("garrison", "guards");
            case ESCORT -> List.of("escort", "scouts");
            case NUMBERS, MIX, HARDY, FIRE -> List.of("add medium", "add large", "mix frames");
            case WALLS -> List.of("siege", "hooked_legs", "wings", "horns");
            case FLIERS -> List.of("wings", "spit");
            case SORCERY -> List.of("wings", "wraith");
            case ARMOUR -> List.of("add large", "spit");
            case AMBUSH, WOODS -> List.of("ears", "eyes", "scouts");
            case WARDS -> List.of("earth", "mix frames");
            case GREAT_BLOWS -> List.of("add small");
            case SWIM -> List.of("wings", "fins", "scouts");
            case CLIMB -> List.of("wings", "hooked_legs");
        };
    }

    /** A change of each score by itself, the score added to an army being its first under other orders. */
    private static Army each(Army army, UnaryOperator<AbominationDesign> change)
    {
        return new Army(army.name(), army.scores().stream().map(score ->
        {
            var arms = new HashMap<AbominationDesign, Arms>();
            score.arms().forEach((body, held) -> arms.put(change.apply(body), held));
            return new Army.Score(score.bodies().stream().map(change).toList(), score.doctrine(), arms);
        }).toList());
    }

    private static Army and(Army army, Army.Score more)
    {
        var scores = new ArrayList<>(army.scores());
        scores.add(more);
        return new Army(army.name(), scores);
    }

    private static AbominationDesign with(AbominationDesign body, AbominationPart part)
    {
        if (body.parts().contains(part))
            return body;
        var parts = new ArrayList<>(body.parts());
        while (!parts.isEmpty() && (parts.size() >= 3 + 2 * body.size().ordinal() || parts.stream().mapToInt(AbominationPart::weight).sum() + part.weight() > 10))
            parts.removeLast();
        parts.add(part);
        return new AbominationDesign(body.size(), body.form(), body.blood(), parts, body.stops(), body.calling(), body.seed(), null, body.shape());
    }

    private static AbominationDesign framed(AbominationDesign body, FrameForm form)
    {
        return new AbominationDesign(body.size(), form, body.blood(), body.parts(), body.stops(), body.calling(), body.seed(), null, body.shape());
    }

    private static Map<String, UnaryOperator<Army>> changes()
    {
        var changes = new LinkedHashMap<String, UnaryOperator<Army>>();
        changes.put("garrison", army -> and(army, army.scores().getFirst().with(new Doctrine(Role.GARRISON, Seek.NEAREST, Losses.TO_THE_LAST, null))));
        changes.put("escort", army -> and(army, Army.squad(8, Army.medium(FrameForm.EARTH, AbominationPart.GRAFT, AbominationPart.ARMS, AbominationPart.SPIT, AbominationPart.CLAWS), Role.ESCORT, Seek.NEAREST, Losses.HALF)));
        changes.put("scouts", army -> and(army, Army.squad(8, Army.small(FrameForm.FLESH, AbominationPart.EYES, AbominationPart.EARS, AbominationPart.WINGS), Role.SCOUT, Seek.NEAREST, Losses.A_QUARTER)));
        changes.put("siege", army -> and(army, army.scores().getFirst().with(new Doctrine(Role.SIEGE, Seek.NEAREST, Losses.HALF, null))));
        var raiders = Army.made().stream().filter(army -> army.name().equals("raiders")).findFirst().orElseThrow().scores();
        changes.put("guards", army -> and(army, raiders.get(2).with(new Doctrine(Role.GARRISON, Seek.NEAREST, Losses.TO_THE_LAST, null))));
        changes.put("kites", army -> and(army, raiders.get(0).with(new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null))));
        changes.put("vanguard", army -> and(army, army.scores().getFirst().with(new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null))));
        for (var part : List.of(AbominationPart.HOOKED_LEGS, AbominationPart.FINS, AbominationPart.WINGS, AbominationPart.EARS, AbominationPart.EYES, AbominationPart.SPIT,
                AbominationPart.HORNS, AbominationPart.ARMS, AbominationPart.CLAWS))
            changes.put(part.getSerializedName(), army -> each(army, body -> with(body, part)));
        changes.put("earth", army -> each(army, body -> framed(body, FrameForm.EARTH)));
        changes.put("metal", army -> each(army, body -> framed(body, FrameForm.METAL)));
        changes.put("wraith", army -> each(army, body -> framed(body, FrameForm.WRAITH)));
        changes.put("mix frames", army -> and(army, recast(army.scores().getFirst())));
        changes.put("add small", army -> and(army, new Army.Score(Collections.nCopies(12, Army.small(FrameForm.FLESH, AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.MAW)),
                new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null))));
        changes.put("add large", army -> and(army, new Army.Score(Collections.nCopies(8, Army.large(FrameForm.EARTH, AbominationPart.CLAWS, AbominationPart.HORNS, AbominationPart.CARAPACE,
                AbominationPart.LEGS)), new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null))));
        changes.put("add medium", army -> and(army, new Army.Score(Collections.nCopies(8, Army.medium(FrameForm.EARTH, AbominationPart.CLAWS, AbominationPart.HORNS, AbominationPart.SPINES,
                AbominationPart.LEGS)), new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null))));
        return changes;
    }

    /** The same squad on another frame that the same lessons don't answer. */
    private static Army.Score recast(Army.Score score)
    {
        var form = score.bodies().getFirst().form() == FrameForm.FLESH ? FrameForm.EARTH : FrameForm.FLESH;
        return new Army.Score(score.bodies().stream().map(body -> framed(body, form)).toList(), score.doctrine());
    }

    @Test
    void sweep() throws IOException
    {
        var random = new SplittableRandom(11);
        var armies = new ArrayList<>(Army.made());
        for (int drawn = 0; drawn < 24; drawn++)
            armies.add(Army.drawn(random));
        var worlds = ConquestSweep.worlds(WorldSize.SMALL, 1);
        var lost = IntStream.range(0, armies.size() * worlds.size()).parallel().mapToObj(index ->
        {
            var army = armies.get(index / worlds.size());
            var plan = worlds.get(index % worlds.size());
            var war = army.wage(plan, plan.spec().seed(), LONGEST);
            var hint = war.account(score -> army.scores().get(score).doctrine().role()).hint();
            return new Lost(army, plan, war, hint.orElse(null));
        }).filter(one -> one.war.outcome() != War.Outcome.WON).toList();

        var byHint = new TreeMap<Hint, List<Lost>>();
        lost.stream().filter(one -> one.hint != null).forEach(one -> byHint.computeIfAbsent(one.hint, any -> new ArrayList<>()).add(one));
        var report = new StringBuilder(String.format("%d lost, %d with no hint%n%-12s", lost.size(), lost.stream().filter(one -> one.hint == null).count(), ""));
        byHint.forEach((hint, wars) -> report.append(String.format(" %11s", hint.name().substring(0, Math.min(7, hint.name().length())) + " " + wars.size())));
        report.append(String.format("%n"));
        changes().forEach((name, change) ->
        {
            report.append(String.format("%-12s", name));
            byHint.forEach((hint, wars) ->
            {
                var sample = wars.stream().limit(SAMPLE).toList();
                var after = sample.parallelStream().map(one -> change.apply(one.army).wage(one.plan, one.plan.spec().seed(), LONGEST)).toList();
                double won = after.stream().filter(war -> war.outcome() == War.Outcome.WON).count() / (double) sample.size();
                double steeped = IntStream.range(0, sample.size()).mapToDouble(index -> after.get(index).steepedShare() - sample.get(index).war.steepedShare()).average().orElse(0);
                report.append(String.format(" %s%3.0f%% %+4.0f", said(hint).contains(name) ? "*" : " ", 100 * won, 100 * steeped));
            });
            report.append(String.format("%n"));
        });
        var file = Path.of("build/conquest-preview/hints.txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.print(report);
    }
}
