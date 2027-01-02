package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class ChampionTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        EssenceRegistry.bootstrap();
    }

    /** Holds and steeps everything but the world's capital, so that whoever comes out of it has nowhere to go but through. */
    private static War surrounded(People people)
    {
        var plan = WorldPlan.of(WorldSpec.of(11, WorldSize.MIDDLING, Land.VERDANT, people));
        var war = new War(plan, 5, 0);
        for (var front : war.fronts)
            if (front.land.index() != plan.capital())
            {
                front.held = true;
                front.seen = true;
                front.steeped = front.thirst;
            }
        war.world.removeIf(squad -> squad.at != plan.capital());
        Chain.trace(plan, war.fronts);
        return war;
    }

    @ParameterizedTest
    @EnumSource(People.class)
    void itComesOutOnceHalfIsLostAndWalksStraightForTheLanding(People people)
    {
        var war = surrounded(people);
        var plan = war.plan;
        int nearest = plan.steps(plan.capital(), plan.landing());
        while (war.outcome() == War.Outcome.FOUGHT && war.second() < 1800)
        {
            war.step();
            var champion = war.champion();
            if (champion == null)
                continue;
            assertThat(plan.steps(champion.at, plan.landing())).isLessThanOrEqualTo(nearest);
            nearest = plan.steps(champion.at, plan.landing());
        }

        assertThat(war.chronicle()).anyMatch(report -> report.kind() == Report.Kind.CHAMPION_ROSE);
        assertThat(war.outcome()).as("nobody stood in its way").isEqualTo(War.Outcome.LOST);
    }

    @Test
    void theLandItStandsOnLosesWhatItDrank()
    {
        var war = surrounded(People.FEUDAL);
        int at = war.plan.territory(war.plan.capital()).neighbours().getFirst();
        war.step();
        assertThat(war.sendOutChampion(true)).isTrue();
        assertThat(war.sendOutChampion(true)).as("there is one of it").isFalse();
        var champion = war.champion();
        champion.at = champion.dest = at;
        double before = war.steeped(at);
        for (int second = 0; second < 25; second++)
            war.step();

        assertThat(before).isEqualTo(1);
        assertThat(war.steeped(at)).isLessThan(0.6);
        for (int second = 0; second < 60; second++)
            war.step();
        assertThat(war.steeped(at)).isLessThan(0.1);
        assertThat(war.front(at).held).isFalse();
    }

    @Test
    void whoeverFoughtItIsRememberedUntilAnotherComesOut()
    {
        var war = surrounded(People.FEUDAL);
        war.land(Collections.nCopies(4, Troop.of(Army.medium(FrameForm.EARTH, AbominationPart.CLAWS))), Doctrine.PLAIN, 3);
        war.step();
        assertThat(war.championFoes()).isEmpty();

        war.sendOutChampion(true);
        war.champion().at = war.champion().dest = war.plan.landing();
        war.step();

        assertThat(war.championFoes()).containsExactly(3);
        var read = War.CODEC.parse(JsonOps.INSTANCE, War.CODEC.encodeStart(JsonOps.INSTANCE, war).getOrThrow()).getOrThrow();
        assertThat(read.championFoes()).containsExactly(3);
        war.fellChampion();
        assertThat(war.championFoes()).as("once it fell").containsExactly(3);
        war.sendOutChampion(true);
        assertThat(war.championFoes()).isEmpty();
    }

    @Test
    void onceFallenItIsToldAndRemembered()
    {
        var war = surrounded(People.HOLY);
        war.sendOutChampion(true);
        assertThat(war.championOut()).isTrue();
        assertThat(war.championFell()).isFalse();

        assertThat(war.fellChampion()).isTrue();

        assertThat(war.championOut()).isFalse();
        assertThat(war.chronicle().getLast().kind()).isEqualTo(Report.Kind.CHAMPION_FELL);
        var read = War.CODEC.parse(JsonOps.INSTANCE, War.CODEC.encodeStart(JsonOps.INSTANCE, war).getOrThrow()).getOrThrow();
        assertThat(read.championFell()).isTrue();
    }
}
