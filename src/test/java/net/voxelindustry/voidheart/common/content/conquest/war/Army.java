package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineTimes;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

import static net.voxelindustry.voidheart.common.content.abomination.AbominationPart.*;
import static net.voxelindustry.voidheart.common.content.conquest.war.Losses.*;
import static net.voxelindustry.voidheart.common.content.conquest.war.Role.*;
import static net.voxelindustry.voidheart.common.content.conquest.war.Seek.*;

/**
 * What a player's factory might be set to make: a score for each of its perches, whose squads it makes one after another.
 */
record Army(String name, List<Score> scores)
{
    /** The portal of four blocks by four, at two essences a tick through each. */
    static final double POUR = 640;

    /** An iron sword behind a shield, an iron axe and a bow, as {@code HeldArmsTest} finds them. */
    static final Arms SWORD = new Arms(5, 0.65, false, true), AXE = new Arms(8, 1.15, false, false), BOW = new Arms(0, 2, true, false);

    record Score(List<AbominationDesign> bodies, Doctrine doctrine, Map<AbominationDesign, Arms> arms)
    {
        Score(List<AbominationDesign> bodies, Doctrine doctrine)
        {
            this(bodies, doctrine, Map.of());
        }

        List<Troop> troops()
        {
            return bodies.stream().map(body -> Troop.of(body, arms.getOrDefault(body, Arms.NONE))).toList();
        }

        Score armed(AbominationDesign body, Arms with)
        {
            var more = new HashMap<>(arms);
            more.put(body, with);
            return new Score(bodies, doctrine, more);
        }

        /** How long a line with so many Grafting Arms takes over it. */
        double seconds(int arms)
        {
            return LineTimes.seconds(bodies, arms);
        }

        Score with(Doctrine other)
        {
            return new Score(bodies, other, arms);
        }
    }

    War wage(WorldPlan plan, long seed, int mostSeconds)
    {
        return wage(plan, seed, mostSeconds, war ->
        {
        });
    }

    /** @param watcher told after each second */
    War wage(WorldPlan plan, long seed, int mostSeconds, Consumer<War> watcher)
    {
        return wage(plan, seed, mostSeconds, Home.PLAIN, watcher);
    }

    /**
     * What an army is sent from.
     *
     * @param perches how many of them stand with their squad as the portal opens, and fill again while nobody goes through
     * @param lines   how many lines make its bodies
     * @param arms    the Grafting Arms on each
     * @param quick   how much faster they beat
     * @param deep    whether land drinks twice as fast
     */
    record Home(int perches, int lines, int arms, double quick, boolean deep)
    {
        static final Home PLAIN = new Home(3, 2, 4, 1, false);

        static Home of(int lines, int arms)
        {
            return new Home(3, lines, arms, 1, false);
        }
    }

    War wage(WorldPlan plan, long seed, int mostSeconds, Home home, Consumer<War> watcher)
    {
        var war = new War(plan, seed, home.deep ? POUR * WarBalance.DEEP : POUR);
        war.deepen(home.deep);
        var troops = scores.stream().map(Score::troops).toList();
        int next = 0;
        double made = seconds(next, home);
        for (int second = 0; second < mostSeconds && war.outcome() == War.Outcome.FOUGHT; second++)
        {
            int score = next % scores.size();
            made = Math.min(made + home.lines * home.quick, seconds(next, home));
            double takes = scores.get(score).seconds(home.arms);
            if (made >= takes && war.land(troops.get(score), scores.get(score).doctrine, score))
            {
                made -= takes;
                next++;
            }
            war.step();
            watcher.accept(war);
        }
        return war;
    }

    Army named(String other)
    {
        return new Army(other, scores);
    }

    Army all(Doctrine doctrine)
    {
        return new Army(name, scores.stream().map(score -> score.with(doctrine)).toList());
    }

    /** The seconds one line takes to fill every perch, from the next squad on. */
    private double seconds(int next, Home home)
    {
        double seconds = 0;
        for (int squad = next; squad < next + home.perches; squad++)
            seconds += scores.get(squad % scores.size()).seconds(home.arms);
        return seconds;
    }

    /** The same bodies in squads of so many. */
    Army inSquadsOf(int count)
    {
        return new Army(name, scores.stream().map(score ->
        {
            var bodies = new ArrayList<AbominationDesign>();
            while (bodies.size() < count)
                bodies.add(score.bodies.get(bodies.size() * score.bodies.size() / count));
            return new Score(bodies, score.doctrine, score.arms);
        }).toList());
    }

    Army reordered(RandomGenerator random)
    {
        return new Army(name, scores.stream().map(score -> score.with(drawnDoctrine(random))).toList());
    }

    static AbominationDesign small(FrameForm form, AbominationPart... parts)
    {
        return design(FrameSize.SMALL, form, Set.of(), parts);
    }

    static AbominationDesign medium(FrameForm form, AbominationPart... parts)
    {
        return design(FrameSize.MEDIUM, form, Set.of(OrganStop.FEROCITY), parts);
    }

    static AbominationDesign large(FrameForm form, AbominationPart... parts)
    {
        return design(FrameSize.LARGE, form, Set.of(OrganStop.FEROCITY, OrganStop.BULK), parts);
    }

    static AbominationDesign design(FrameSize size, FrameForm form, Set<OrganStop> stops, AbominationPart... parts)
    {
        return new AbominationDesign(size, form, BloodTier.ICHOR, List.of(parts), stops, Calling.GUARDIAN, 0);
    }

    static AbominationDesign upright(FrameForm form, AbominationPart... parts)
    {
        return risen(medium(form, parts));
    }

    private static AbominationDesign risen(AbominationDesign body)
    {
        return new AbominationDesign(body.size(), body.form(), body.blood(), body.parts(), body.stops(), body.calling(), body.seed(), null, BodyShape.BIPED);
    }

    static Score squad(int count, AbominationDesign body, Role role, Seek seek, Losses losses)
    {
        return new Score(Collections.nCopies(count, body), new Doctrine(role, seek, losses, null));
    }

    static Score mixed(int count, AbominationDesign body, int others, AbominationDesign other, Role role, Seek seek, Losses losses)
    {
        var bodies = new ArrayList<>(Collections.nCopies(count, body));
        bodies.addAll(Collections.nCopies(others, other));
        return new Score(bodies, new Doctrine(role, seek, losses, null));
    }

    static List<Army> made()
    {
        var swarm = small(FrameForm.FLESH, LEGS, CLAWS, MAW);
        var spitter = small(FrameForm.FLESH, SPIT, LEGS, EARS);
        var ox = medium(FrameForm.EARTH, CLAWS, MAW, HORNS, SPINES, ARMS);
        var wall = medium(FrameForm.METAL, CARAPACE, SPINES, BELLOWS, CLAWS, ARMS);
        var archer = medium(FrameForm.FLESH, SPIT, CLAWS, LEGS, EYES, CARAPACE);
        var kite = medium(FrameForm.FLESH, WINGS, SPIT, CLAWS, LEGS, EARS);
        var ghost = medium(FrameForm.WRAITH, CLAWS, MAW, LEGS, EARS, SPINES);
        var climber = medium(FrameForm.FLESH, HOOKED_LEGS, CLAWS, MAW, LEGS, EARS);
        var swimmer = medium(FrameForm.FLESH, FINS, CLAWS, MAW, LEGS, EARS);
        var giant = large(FrameForm.FLESH, CLAWS, FEEDING_MOUTH, CARAPACE, HORNS, SPINES, EARS, LEGS);
        var titan = large(FrameForm.METAL, CLAWS, FEEDING_MOUTH, CARAPACE, HORNS, SPINES, EARS, LEGS);
        var ram = large(FrameForm.EARTH, HORNS, CLAWS, MAW, ARMS, CARAPACE, SPINES, POUCH);
        var healer = medium(FrameForm.EARTH, GRAFT, ARMS, POUCH, SPIT, CLAWS);
        var watcher = small(FrameForm.FLESH, EYES, EARS, WINGS);
        var guard = upright(FrameForm.METAL, CARAPACE, CLAWS, SPINES, BELLOWS);
        var reaver = upright(FrameForm.EARTH, CLAWS, MAW, LEGS, HORNS, SPINES);
        var bowman = upright(FrameForm.FLESH, CLAWS, LEGS, EYES, CARAPACE);

        return List.of(
                new Army("swarm", List.of(squad(12, swarm, VANGUARD, NEAREST, HALF))),
                new Army("oxen", List.of(squad(8, ox, VANGUARD, NEAREST, HALF))),
                new Army("wall and archers", List.of(mixed(5, wall, 4, archer, VANGUARD, NEAREST, HALF))),
                new Army("kites", List.of(squad(8, kite, VANGUARD, WEAKEST, A_QUARTER))),
                new Army("ghosts", List.of(squad(8, ghost, VANGUARD, WEAKEST, HALF))),
                new Army("climbers", List.of(squad(8, climber, SIEGE, NEAREST, HALF))),
                new Army("swimmers", List.of(squad(8, swimmer, VANGUARD, NEAREST, HALF))),
                new Army("giants", List.of(squad(8, giant, VANGUARD, NEAREST, HALF))),
                new Army("titans", List.of(squad(8, titan, VANGUARD, NEAREST, TO_THE_LAST))),
                new Army("siege train", List.of(squad(8, ram, SIEGE, NEAREST, HALF), mixed(6, ox, 3, archer, VANGUARD, WEAKEST, HALF),
                        squad(8, wall, GARRISON, NEAREST, TO_THE_LAST))),
                new Army("raiders", List.of(squad(8, kite, RAIDER, NEAREST, HALF), squad(8, ox, VANGUARD, WEAKEST, HALF), squad(8, wall, GARRISON, NEAREST, HALF))),
                new Army("combined", List.of(mixed(4, wall, 4, archer, VANGUARD, WEAKEST, HALF), squad(8, climber, SIEGE, NEAREST, HALF),
                        squad(8, watcher, SCOUT, NEAREST, A_QUARTER), squad(8, ox, VANGUARD, NEAREST, HALF), squad(8, wall, GARRISON, NEAREST, TO_THE_LAST),
                        squad(8, healer, ESCORT, NEAREST, HALF))),
                new Army("men at arms", List.of(squad(8, guard, VANGUARD, NEAREST, HALF).armed(guard, SWORD))),
                new Army("axes", List.of(squad(8, reaver, VANGUARD, NEAREST, HALF).armed(reaver, AXE))),
                new Army("shields and bows", List.of(mixed(5, guard, 4, bowman, VANGUARD, NEAREST, HALF).armed(guard, SWORD).armed(bowman, BOW))),
                new Army("armed host", List.of(mixed(4, guard, 4, bowman, VANGUARD, WEAKEST, HALF).armed(guard, SWORD).armed(bowman, BOW), squad(8, climber, SIEGE, NEAREST, HALF),
                        squad(8, watcher, SCOUT, NEAREST, A_QUARTER), squad(8, reaver, VANGUARD, NEAREST, HALF).armed(reaver, AXE),
                        squad(8, guard, GARRISON, NEAREST, TO_THE_LAST).armed(guard, SWORD), squad(8, healer, ESCORT, NEAREST, HALF))));
    }

    static Army drawn(RandomGenerator random)
    {
        var scores = new ArrayList<Score>();
        int count = 1 + random.nextInt(4);
        for (int score = 0; score < count; score++)
            scores.add(drawnScore(random));
        return new Army("drawn", scores);
    }

    /** Another army a few choices away. */
    Army changed(RandomGenerator random)
    {
        var changed = new ArrayList<>(scores);
        int at = random.nextInt(changed.size());
        var score = changed.get(at);
        switch (random.nextInt(6))
        {
            case 0 -> changed.set(at, drawnScore(random));
            case 1 -> changed.set(at, score.with(drawnDoctrine(random)));
            case 2 ->
            {
                if (changed.size() < 5)
                    changed.add(drawnScore(random));
            }
            case 3 ->
            {
                if (changed.size() > 1)
                    changed.remove(at);
            }
            default ->
            {
                var body = score.bodies.getFirst();
                var drawn = drawnParts(body.size(), body.form(), random, new ArrayList<>(body.parts()));
                var other = body.biped() ? risen(drawn) : drawn;
                var bodies = score.bodies.stream().map(held -> held.equals(body) ? other : held).toList();
                changed.set(at, new Score(bodies, score.doctrine).armed(other, score.arms.getOrDefault(body, Arms.NONE)));
            }
        }
        return new Army(name, changed);
    }

    private static Doctrine drawnDoctrine(RandomGenerator random)
    {
        return new Doctrine(pick(Role.values(), random), pick(Seek.values(), random), pick(Losses.values(), random), null);
    }

    private static Score drawnScore(RandomGenerator random)
    {
        var size = pick(FrameSize.values(), random);
        var body = drawnParts(size, pick(new FrameForm[] { FrameForm.FLESH, FrameForm.EARTH, FrameForm.METAL, FrameForm.WRAITH }, random), random, new ArrayList<>());
        int count = MusterBalance.LEAST + random.nextInt(MusterBalance.MOST - MusterBalance.LEAST + 1);
        var score = new Score(Collections.nCopies(count, body), drawnDoctrine(random));
        if (random.nextInt(3) > 0)
            return score;
        var risen = risen(body);
        return new Score(Collections.nCopies(count, risen), score.doctrine).armed(risen, pick(new Arms[] { SWORD, AXE, BOW }, random));
    }

    private static AbominationDesign drawnParts(FrameSize size, FrameForm form, RandomGenerator random, List<AbominationPart> kept)
    {
        var open = new ArrayList<>(List.of(LEGS, CLAWS, MAW, POUCH, ARMS, HOOKED_LEGS, FINS, WINGS, HORNS, SPINES, SPIT, FEEDING_MOUTH, EYES, EARS, CARAPACE, BELLOWS));
        if (!kept.isEmpty())
            kept.remove(random.nextInt(kept.size()));
        open.removeAll(kept);
        int slots = 3 + 2 * size.ordinal();
        int budget = 10;
        for (var part : kept)
            budget -= part.weight();
        while (kept.size() < slots && !open.isEmpty())
        {
            var part = open.remove(random.nextInt(open.size()));
            boolean secondMouth = part == MAW && kept.contains(FEEDING_MOUTH) || part == FEEDING_MOUTH && kept.contains(MAW);
            if (secondMouth || part.weight() > budget)
                continue;
            budget -= part.weight();
            kept.add(part);
        }
        var stops = size == FrameSize.SMALL ? Set.<OrganStop>of() : size == FrameSize.MEDIUM ? Set.of(OrganStop.FEROCITY) : Set.of(OrganStop.FEROCITY, OrganStop.BULK);
        return design(size, form, stops, kept.toArray(AbominationPart[]::new));
    }

    private static <T> T pick(T[] from, RandomGenerator random)
    {
        return from[random.nextInt(from.length)];
    }

    String told()
    {
        var told = new StringBuilder();
        for (var score : scores)
        {
            var body = score.bodies.getFirst();
            var held = score.arms.getOrDefault(body, Arms.NONE);
            told.append(String.format("      %d %s %s%s %s, %s %s %s%n", score.bodies.size(), body.size(), body.form().getSerializedName(),
                    !body.biped() ? "" : held == BOW ? " upright, bows" : held == AXE ? " upright, axes" : held == SWORD ? " upright, swords and shields" : " upright",
                    body.parts().stream().map(AbominationPart::getSerializedName).toList(), score.doctrine.role(), score.doctrine.seek(), score.doctrine.losses()));
        }
        return told.toString();
    }
}
