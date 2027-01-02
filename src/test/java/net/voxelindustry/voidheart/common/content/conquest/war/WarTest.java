package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WarTest
{
    private static final int       LONGEST = 6 * 3600;
    private static final WorldPlan SMALL   = WorldPlan.of(WorldSpec.of(3, WorldSize.SMALL, Land.ARID, People.WILDS));
    private static final Doctrine  ONWARD  = new Doctrine(Role.VANGUARD, Seek.NEAREST, Losses.HALF, null);

    private static Army army(String name)
    {
        return Army.made().stream().filter(army -> army.name().equals(name)).findFirst().orElseThrow();
    }

    private static List<Troop> squad(int count)
    {
        return Collections.nCopies(count, Troop.of(Army.medium(FrameForm.EARTH, AbominationPart.CLAWS)));
    }

    @Test
    void step_givenTheSameSquads_thenTheSameWar()
    {
        var one = army("combined").wage(SMALL, 5, 3600);
        var other = army("combined").wage(SMALL, 5, 3600);

        assertThat(one.chronicle()).isNotEmpty().isEqualTo(other.chronicle());
        assertThat(one.steepedShare()).isEqualTo(other.steepedShare());
    }

    @Test
    void step_givenAWellMadeArmyOnASmallWorld_thenItIsTakenWholeWithinHours()
    {
        var war = army("combined").wage(SMALL, 5, LONGEST);

        assertThat(war.outcome()).isEqualTo(War.Outcome.WON);
        assertThat(war.heldShare()).isEqualTo(1);
        assertThat(war.steepedShare()).isEqualTo(1);
        assertThat(war.second()).isBetween(3600, 4 * 3600);
        assertThat(war.essenceDrunk()).isGreaterThanOrEqualTo(SMALL.territories().stream().mapToDouble(land -> WarBalance.THIRST * land.site().thirst).sum() - 1);
    }

    @Test
    void step_givenNobodySent_thenTheWorldComesForTheLanding()
    {
        var war = new War(SMALL, 1, Army.POUR);
        while (war.outcome() == War.Outcome.FOUGHT && war.second() < LONGEST)
            war.step();

        assertThat(war.outcome()).isEqualTo(War.Outcome.LOST);
        assertThat(war.chronicle().getLast().kind()).isEqualTo(Report.Kind.LANDING_FELL);
        assertThat(war.land(squad(8), ONWARD, 0)).isFalse();
    }

    @Test
    void deepen_givenTwiceTheEssence_thenLandIsSteepedInHalfTheTimeForAsMuch()
    {
        var plain = steepLanding(false);
        var deep = steepLanding(true);

        assertThat((double) deep.second()).isCloseTo(plain.second() / WarBalance.DEEP, within(2D));
        assertThat(deep.essenceDrunk()).isCloseTo(plain.essenceDrunk(), within(2 * WarBalance.DRINKS * WarBalance.DEEP));
    }

    private static War steepLanding(boolean deep)
    {
        var war = new War(SMALL, 1, Army.POUR * (deep ? WarBalance.DEEP : 1));
        war.deepen(deep);
        var landing = war.front(SMALL.landing());
        while (landing.steeped < landing.thirst && war.second() < LONGEST)
            war.step();
        return war;
    }

    @Test
    void land_givenAFullFarSide_thenRefusedUntilThereIsRoom()
    {
        var war = new War(SMALL, 1, Army.POUR);
        int taken = Troop.room(squad(12));
        for (int squad = 0; squad < WarBalance.room(WorldSize.SMALL) / taken; squad++)
            assertThat(war.land(squad(12), ONWARD, 0)).isTrue();

        assertThat(war.room()).isLessThan(taken);
        assertThat(war.land(squad(12), ONWARD, 0)).isFalse();
    }

    @Test
    void step_givenTwoWornSquadsOfOneScore_thenTheyJoinUpToTheSizeTheySetOutAt()
    {
        for (int size : new int[] { 12, 16 })
        {
            var war = new War(SMALL, 7, 0);
            for (int squad = 0; squad < 2; squad++)
                war.land(squad(size), ONWARD, 0);
            war.army.forEach(squad -> squad.ranks.getFirst().pool *= 0.4);
            for (int second = 0; second < WarBalance.ORDERS_EVERY; second++)
                war.step();

            assertThat(war.army).as("two squads of %d, each down to two in five", size).hasSize(1);
        }
    }

    @Test
    void step_givenLandCutOffFromTheLanding_thenItHealsInsteadOfDrinking()
    {
        var war = new War(SMALL, 1, Army.POUR);
        var island = farthest();
        war.front(island).held = true;
        war.front(island).steeped = 50_000;
        war.world.removeIf(squad -> squad.at == island);
        Chain.trace(SMALL, war.fronts);

        double before = war.front(island).steeped;
        for (int second = 0; second < 10; second++)
            war.step();

        assertThat(war.front(island).steeped).isLessThan(before);
        assertThat(war.front(SMALL.landing()).steeped).isGreaterThan(0);
    }

    private static int farthest()
    {
        int farthest = SMALL.landing();
        for (var territory : SMALL.territories())
            if (SMALL.steps(SMALL.landing(), territory.index()) > SMALL.steps(SMALL.landing(), farthest))
                farthest = territory.index();
        return farthest;
    }

    @Test
    void trace_givenAChain_thenEachLinkHoldsWhatLiesBehindIt()
    {
        var fronts = new Front[SMALL.size()];
        for (int index = 0; index < fronts.length; index++)
            fronts[index] = new Front(SMALL.territory(index));
        var way = new ArrayList<Integer>();
        for (int at = farthest(); at != SMALL.landing(); at = closer(at))
            way.addFirst(at);
        way.addFirst(SMALL.landing());
        way.forEach(index -> fronts[index].held = true);

        Chain.trace(SMALL, fronts);

        assertThat(way).allMatch(index -> fronts[index].joined);
        assertThat(fronts[way.getLast()].behind).isZero();
        assertThat(fronts[way.getFirst()].behind).isEqualTo(way.size() - 1);

        fronts[way.get(1)].held = false;
        Chain.trace(SMALL, fronts);

        assertThat(fronts[way.getLast()].joined).isFalse();
    }

    private static int closer(int from)
    {
        for (int near : SMALL.territory(from).neighbours())
            if (SMALL.steps(SMALL.landing(), near) < SMALL.steps(SMALL.landing(), from))
                return near;
        throw new AssertionError();
    }

    @Test
    void of_givenLossesOrTime_thenTheAlarmRises()
    {
        assertThat(Alarm.of(0, 0)).isEqualTo(Alarm.UNAWARE);
        assertThat(Alarm.of(0.02, 0)).isEqualTo(Alarm.ROUSED);
        assertThat(Alarm.of(0.5, 0)).isEqualTo(Alarm.UNITED);
        assertThat(Alarm.of(0, 9)).isEqualTo(Alarm.DESPERATE);
    }

    @Test
    void crossing_givenARaiderLooseBeside_thenHostsTakeLonger()
    {
        var war = new War(SMALL, 1, Army.POUR);
        var host = war.raise(List.of(new Rank(Defenders.LEVY, 10)), SMALL.capital(), false);
        int next = SMALL.territory(SMALL.capital()).neighbours().getFirst();
        double usual = war.paths.crossing(host, next);

        war.front(next).harried = true;

        assertThat(war.paths.crossing(host, next)).isGreaterThan(usual * 1.5);
    }

    @Test
    void step_givenAnEscortBesideASquad_thenItBearsMoreBeforeItFallsBack()
    {
        assertThat(leftAsItFallsBack(Role.ESCORT)).isLessThan(leftAsItFallsBack(Role.VANGUARD));
    }

    private static int leftAsItFallsBack(Role beside)
    {
        var war = new War(SMALL, 1, Army.POUR);
        war.land(squad(12), ONWARD, 0);
        war.land(squad(12), new Doctrine(beside, Seek.NEAREST, Losses.TO_THE_LAST, null), 1);
        var ward = war.army.getFirst();
        for (var squad : war.army)
            squad.at = squad.dest = SMALL.capital();
        war.raise(List.of(new Rank(Defenders.LEVY, 400)), SMALL.capital(), true);
        while (!ward.broken && ward.health() > 0)
            war.step();
        return ward.count();
    }

    /** The feature is only worth having if what is sent and how it is ordered change who wins. */
    @Test
    void wage_givenDesignsAndDoctrines_thenTheyDecideWhoWins()
    {
        var raiders = army("raiders");
        var pressing = new Doctrine(Role.SIEGE, Seek.NEAREST, Losses.HALF, null);
        var ordered = new Army("ordered", List.of(raiders.scores().get(0).with(new Doctrine(Role.SIEGE, Seek.RICHEST, Losses.A_QUARTER, null)),
                raiders.scores().get(1).with(new Doctrine(Role.GARRISON, Seek.NEAREST, Losses.HALF, null)), raiders.scores().get(2).with(pressing)));
        var idle = raiders.all(new Doctrine(Role.SCOUT, Seek.NEAREST, Losses.HALF, null)).named("idle");
        var fights = ConquestSweep.fight(List.of(ordered, raiders, idle, army("oxen")), ConquestSweep.worlds(WorldSize.MIDDLING, 1), Army.Home.of(1, 4));

        double well = rate(fights, "ordered");
        assertThat(well).isBetween(0.35, 0.85);
        assertThat(rate(fights, "raiders")).isLessThan(well - 0.15);
        assertThat(rate(fights, "idle")).isZero();
        assertThat(rate(fights, "oxen")).isLessThan(0.1);
    }

    private static double rate(List<ConquestSweep.Fought> fights, String army)
    {
        return ConquestSweep.rate(fights.stream().filter(fought -> fought.army().name().equals(army)).toList());
    }
}
