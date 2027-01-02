package net.voxelindustry.voidheart.client.scene;

import net.voxelindustry.voidheart.client.scene.ConquestCue.Cast;
import net.voxelindustry.voidheart.client.scene.ConquestCue.March;
import net.voxelindustry.voidheart.client.scene.Scene.Change;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StagedWarTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 200, 200, 200 });
    private static final WorldSpec     WORLD    = WorldSpec.of(7, WorldSize.SMALL, Land.VERDANT, People.FEUDAL);
    private static final Moment        BEFORE   = new Moment(0, -100);

    private final Campaign campaign = new Campaign(WORLD);
    private final int      landing  = campaign.way()[0], next = campaign.way()[1], beyond = campaign.way()[2];

    private StagedWar war(List<Cast> rites, List<Change> pulled)
    {
        return new StagedWar(campaign.war(BEFORE, rites, pulled), TIMELINE);
    }

    private static Moment at(int tick)
    {
        return new Moment(0, tick);
    }

    @Test
    void theWayRunsFromTheLandingToTheCapitalEachBesideTheLast()
    {
        var plan = campaign.plan();
        var way = campaign.way();

        assertThat(way[0]).isEqualTo(plan.landing());
        assertThat(way[way.length - 1]).isEqualTo(plan.capital());
        for (int step = 1; step < way.length; step++)
            assertThat(plan.territory(way[step]).neighbours()).contains(way[step - 1]);
    }

    @Test
    void landIsHeldOnceTheArmyIsOnItAndNobodyOfTheWorldsIsLeft()
    {
        campaign.holds(BEFORE, 1);
        campaign.march(BEFORE, landing, 8, List.of(new March(at(20), at(60), next)));
        campaign.defend(next, "levy", 6, at(70), at(100));
        var war = war(List.of(), List.of());

        assertThat(war.at(10).fields().get(landing).held()).isTrue();
        assertThat(war.at(80).fields().get(next).held()).isFalse();
        assertThat(war.at(80).fields().get(next).fought()).isTrue();
        assertThat(war.at(100).fields().get(next).held()).isTrue();
        assertThat(war.at(100).fields().get(next).fought()).isFalse();
    }

    @Test
    void whoMarchesIsToldByHowFarTheyAre()
    {
        campaign.march(BEFORE, landing, 8, List.of(new March(at(20), at(60), next)));
        var war = war(List.of(), List.of());

        assertThat(war.at(19).hosts().getFirst().marching()).isFalse();
        var marching = war.at(50).hosts().getFirst();
        assertThat(marching.marching()).isTrue();
        assertThat(marching.bound()).isEqualTo(next);
        assertThat(marching.along()).isCloseTo(0.75F, within(1.0E-4F));
        assertThat(marching.crossing()).isCloseTo(2, within(1.0E-4F));
        assertThat(war.at(60).hosts().getFirst().at()).isEqualTo(next);
    }

    @Test
    void theStruckFallOneAfterAnotherAndTheLastWithTheirSquad()
    {
        campaign.holds(BEFORE, 1);
        campaign.defend(next, "levy", 6, at(40), at(100));
        var war = war(List.of(), List.of());

        int before = 6;
        for (int tick = 0; tick < 100; tick++)
        {
            int left = war.at(tick).hosts().stream().filter(host -> !host.army()).mapToInt(host -> host.count()).sum();
            assertThat(left).as("who is left at %s", tick).isBetween(Math.max(1, before - 1), before);
            before = left;
        }
        assertThat(war.at(100).hosts()).allMatch(host -> host.army());
    }

    @Test
    void whoStandsWhereNobodyHasSeenIsLeftOut()
    {
        campaign.holds(BEFORE, 1);
        campaign.defend(beyond, "levy", 6);
        assertThat(campaign.plan().territory(landing).neighbours()).doesNotContain(beyond);

        assertThat(war(List.of(), List.of()).at(50).hosts()).allMatch(host -> host.army());
    }

    @Test
    void landDrinksAtAnEvenPace()
    {
        campaign.steep(next, at(40), at(140));
        var war = war(List.of(), List.of());

        assertThat(war.at(30).fields().get(next).steeped()).isZero();
        assertThat(war.at(90).fields().get(next).steeped()).isCloseTo(0.5F, within(1.0E-4F));
        assertThat(war.at(190).fields().get(next).steeped()).isEqualTo(1);
    }

    @Test
    void aRiteWorksUntilItIsToFadeHoweverLongItWouldLast()
    {
        var war = war(List.of(new Cast(at(20), landing, Aid.FIERY, Moment.NEVER), new Cast(at(20), next, Aid.FIERY, at(160))), List.of());

        assertThat(war.at(19).fields().get(next).rite()).isEmpty();
        assertThat(war.at(20).fields().get(landing).rite()).hasValueSatisfying(rite -> assertThat(rite.age()).isZero());
        assertThat(war.at(190).fields().get(landing).rite()).hasValueSatisfying(rite -> assertThat(rite.age()).isEqualTo(8));
        assertThat(war.at(20).fields().get(next).rite()).hasValueSatisfying(rite -> assertThat(rite.works()).isTrue());
        assertThat(war.at(150).fields().get(next).rite()).hasValueSatisfying(rite -> assertThat(rite.works()).isTrue());
        assertThat(war.at(190).fields().get(next).rite()).hasValueSatisfying(rite -> assertThat(rite.works()).isFalse());
    }

    @Test
    void aWonWorldIsHauledFromTheFirstPullToTheLast()
    {
        var war = war(List.of(), List.of(new Change(at(50), at(150), HaulBalance.SECONDS)));

        assertThat(war.haul(49)).isEmpty();
        assertThat(war.at(49).outcome()).isEqualTo(War.Outcome.FOUGHT);
        assertThat(war.at(50).outcome()).isEqualTo(War.Outcome.WON);
        assertThat(war.haul(100)).hasValueSatisfying(haul ->
        {
            assertThat(haul.stage()).isEqualTo(HaulSight.Stage.PULLS);
            assertThat(haul.pulled()).isEqualTo(HaulBalance.SECONDS / 2);
        });
        assertThat(war.haul(150)).hasValueSatisfying(haul -> assertThat(haul.stage()).isEqualTo(HaulSight.Stage.GONE));
        assertThat(war.pace(10)).isOne();
        assertThat(war.pace(100)).isEqualTo(HaulBalance.SECONDS / 5);
    }
}
