package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.world.Ground;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.Territory;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ClashTest
{
    private static final Doctrine DOCTRINE = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null);

    private static WorldSpec spec(People people)
    {
        return new WorldSpec(0, WorldSize.MIDDLING, Land.HIGHLAND, people, Set.of());
    }

    private static Front front(Ground ground, double walls)
    {
        var front = new Front(new Territory(0, 0, 0, 1, ground, Site.NONE, false, List.of()));
        front.walls = walls;
        return front;
    }

    private static Squad army(int count, AbominationDesign design)
    {
        return new Squad(0, 0, DOCTRINE, List.of(new Rank(Troop.of(design), count)), 0, false);
    }

    private static Squad world(int count, Troop troop)
    {
        return new Squad(1, 0, null, List.of(new Rank(troop, count)), 0, false);
    }

    /** Health the world's side has lost after some seconds against the army's. */
    private static double lost(People people, Front front, Squad army, Squad world, int seconds, boolean ambush)
    {
        double before = world.health();
        var lessons = new Lessons(spec(people));
        for (int second = 0; second < seconds; second++)
            Clash.second(spec(people), lessons, front, List.of(army), List.of(world), ambush);
        return before - world.health();
    }

    private static double lost(Front front, AbominationDesign design)
    {
        return lost(People.FEUDAL, front, army(4, design), world(30, Defenders.LEVY), 5, false);
    }

    @Test
    void second_givenWalls_thenOnlyThoseWhoPassThemStrikeAtFullForce()
    {
        var walker = Army.medium(FrameForm.EARTH, AbominationPart.CLAWS);
        var climber = Army.medium(FrameForm.EARTH, AbominationPart.CLAWS, AbominationPart.HOOKED_LEGS);

        assertThat(lost(front(Ground.PLAIN, 5000), walker)).isLessThan(lost(front(Ground.PLAIN, 0), walker) * 0.3);
        assertThat(lost(front(Ground.PLAIN, 5000), climber)).isCloseTo(lost(front(Ground.PLAIN, 0), climber), within(1e-6));
    }

    @Test
    void second_givenHorns_thenWallsComeDownSooner()
    {
        var bare = front(Ground.PLAIN, 5000);
        var horned = front(Ground.PLAIN, 5000);

        lost(bare, Army.medium(FrameForm.EARTH));
        lost(horned, Army.medium(FrameForm.EARTH, AbominationPart.HORNS));

        assertThat(5000 - horned.walls).isGreaterThan(2 * (5000 - bare.walls));
    }

    @Test
    void second_givenHills_thenClimbersFightBetterThanWalkers()
    {
        assertThat(lost(front(Ground.HILLS, 0), Army.medium(FrameForm.EARTH))).isLessThan(lost(front(Ground.PLAIN, 0), Army.medium(FrameForm.EARTH)));
        assertThat(lost(front(Ground.HILLS, 0), Army.medium(FrameForm.EARTH, AbominationPart.HOOKED_LEGS)))
                .isGreaterThan(1.5 * lost(front(Ground.HILLS, 0), Army.medium(FrameForm.EARTH)));
    }

    @Test
    void second_givenAPass_thenFewerCanStrikeAtOnce()
    {
        var many = Army.medium(FrameForm.EARTH);
        double open = lost(People.FEUDAL, front(Ground.PLAIN, 0), army(10, many), world(60, Defenders.LEVY), 3, false);
        double narrow = lost(People.FEUDAL, front(Ground.PASS, 0), army(10, many), world(60, Defenders.LEVY), 3, false);

        assertThat(narrow).isLessThan(open / 2);
    }

    @Test
    void second_givenAGreaterSquadOnNarrowGround_thenMoreOfItStrikeAtOnce()
    {
        var walker = Army.medium(FrameForm.EARTH, AbominationPart.CLAWS);
        int usual = WarBalance.SQUAD_MOST;
        double twelve = lost(People.FEUDAL, front(Ground.PASS, 0), army(usual, walker), world(60, Defenders.LEVY), 1, false);
        double sixteen = lost(People.FEUDAL, front(Ground.PASS, 0), army(usual + 4, walker), world(60, Defenders.LEVY), 1, false);

        assertThat(army(usual, walker).greater()).isFalse();
        assertThat(sixteen).isGreaterThan(twelve * 1.2);
    }

    @Test
    void second_givenAnAmbush_thenTheArmyIsHurtMoreAndStrikesLess()
    {
        var caught = army(6, Army.medium(FrameForm.EARTH));
        var ready = army(6, Army.medium(FrameForm.EARTH));

        double byCaught = lost(People.WILDS, front(Ground.PLAIN, 0), caught, world(20, Defenders.PACKBEAST), 5, true);
        double byReady = lost(People.WILDS, front(Ground.PLAIN, 0), ready, world(20, Defenders.PACKBEAST), 5, false);

        assertThat(caught.health()).isLessThan(ready.health());
        assertThat(byCaught).isLessThan(byReady);
    }

    @Test
    void second_givenMachines_thenThereIsNothingToFeedOn()
    {
        var troop = Army.medium(FrameForm.FLESH, AbominationPart.FEEDING_MOUTH);
        var fed = army(6, troop);
        var starved = army(6, troop);

        lost(People.FEUDAL, front(Ground.PLAIN, 0), fed, world(12, Defenders.AUTOMATON), 20, false);
        lost(People.MACHINES, front(Ground.PLAIN, 0), starved, world(12, Defenders.AUTOMATON), 20, false);

        assertThat(starved.health()).isLessThan(fed.health());
    }

    @Test
    void second_givenABlowFarPastWhatABodyBears_thenTheRestIsWasted()
    {
        var heavy = Troop.ofWorld("heavy", 200, 400, 2, 0, 0.3, 6, Harm.MAGIC);
        var heavier = Troop.ofWorld("heavier", 200, 800, 2, 0, 0.3, 6, Harm.MAGIC);

        assertThat(hurtBy(heavier, Army.small(FrameForm.FLESH))).isCloseTo(hurtBy(heavy, Army.small(FrameForm.FLESH)), within(1e-6));
    }

    private static double hurtBy(Troop foe, AbominationDesign design)
    {
        var army = army(12, design);
        double before = army.health();
        lost(People.FEUDAL, front(Ground.PLAIN, 0), army, world(1, foe), 1, false);
        return before - army.health();
    }

    @Test
    void second_givenAScoutLookingOn_thenHardGroundCostsLess()
    {
        var watched = front(Ground.HILLS, 0);
        watched.watched = true;

        assertThat(lost(watched, Army.medium(FrameForm.EARTH))).isGreaterThan(1.4 * lost(front(Ground.HILLS, 0), Army.medium(FrameForm.EARTH)));
    }

    @Test
    void second_givenTwoSidesThatMend_thenOneOfThemStillFallsInTheEnd()
    {
        var front = front(Ground.PLAIN, 0);
        var army = army(12, Army.medium(FrameForm.METAL, AbominationPart.CARAPACE));
        var world = world(60, Defenders.HEALER);
        var lessons = new Lessons(spec(People.HOLY));

        int second = 0;
        while (army.health() > 0 && world.health() > 0 && second++ < 7200)
            Clash.second(spec(People.HOLY), lessons, front, List.of(army), List.of(world), false);

        assertThat(second).isLessThan(7200);
    }

    @Test
    void pastArmour_givenHeavierBlows_thenAGreaterShareGoesThrough()
    {
        assertThat(Clash.pastArmour(4, 16) / 4).isLessThan(Clash.pastArmour(40, 16) / 40);
        assertThat(Clash.pastArmour(10, 0)).isEqualTo(10);
    }

    @Test
    void second_givenBows_thenTheyShootOverTheLineAndCorrodeNobody()
    {
        var bowman = Army.upright(FrameForm.FLESH, AbominationPart.CLAWS);
        var archers = new Squad(0, 0, DOCTRINE, List.of(new Rank(Troop.of(Army.medium(FrameForm.METAL)), 4), new Rank(Troop.of(bowman, Army.BOW), 6)), 0, false);
        var alone = army(4, Army.medium(FrameForm.METAL));

        assertThat(lost(People.FEUDAL, front(Ground.PLAIN, 0), archers, world(60, Defenders.LEVY), 5, false))
                .isGreaterThan(1.3 * lost(People.FEUDAL, front(Ground.PLAIN, 0), alone, world(60, Defenders.LEVY), 5, false));
    }
}
