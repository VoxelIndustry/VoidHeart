package net.voxelindustry.voidheart.common.content.conquest.war;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class StormTest
{
    private final Storm.Watch watch = new Storm.Watch();

    @Test
    void onlyWhatOutweighsTheGuardIsWarnedOf()
    {
        watch.look(1, 100, 110, false);
        assertThat(watch.storm).isEqualTo(Storm.NONE);
        assertThat(watch.warnings).isZero();

        watch.look(2, 100, 130, false);
        assertThat(watch.storm).isEqualTo(Storm.COMES);
        assertThat(watch.warnings).isOne();

        watch.look(3, 100, 90, true);
        assertThat(watch.storm).as("it goes on until it is well beaten").isEqualTo(Storm.BREAKS);
    }

    @Test
    void theHornIsRareHoweverOftenTheyCome()
    {
        for (int second = 0; second < WarBalance.WARNS_EVERY * 2; second++)
            watch.look(second, 100, second % 40 < 20 ? 300 : 0, false);

        assertThat(watch.warnings).isEqualTo(2);
    }

    /** One that began too soon after the last horn is warned of as soon as it may blow again, and so is one that goes on. */
    @Test
    void noStormGoesOnUnwarnedOf()
    {
        watch.look(1, 100, 300, false);
        watch.look(2, 100, 0, false);
        for (int second = 60; second <= WarBalance.WARNS_EVERY; second++)
            watch.look(second, 100, 300, true);
        assertThat(watch.warnings).isOne();
        watch.look(WarBalance.WARNS_EVERY + 1, 100, 300, true);
        assertThat(watch.warnings).isEqualTo(2);
        for (int second = 2; second <= WarBalance.WARNS_EVERY + 1; second++)
            watch.look(WarBalance.WARNS_EVERY + second, 100, 300, true);
        assertThat(watch.warnings).isEqualTo(3);
    }

    @Test
    void oneThatNeverArrivedWasNotThrownBack()
    {
        watch.look(1, 100, 300, false);
        assertThat(watch.look(2, 100, 0, false)).isFalse();

        watch.look(3, 100, 300, true);
        assertThat(watch.look(4, 100, 200, true)).isFalse();
        assertThat(watch.look(5, 100, 30, true)).isTrue();
        assertThat(watch.look(6, 100, 30, true)).as("told once").isFalse();
    }

    private static War war(People people)
    {
        var war = new War(WorldPlan.of(WorldSpec.of(11, WorldSize.MIDDLING, Land.VERDANT, people)), 5, 0);
        war.step();
        return war;
    }

    @ParameterizedTest
    @EnumSource(People.class)
    void anUnguardedLandingIsWarnedAboutBeforeItIsLost(People people)
    {
        var war = war(people);
        assertThat(war.storm()).isEqualTo(Storm.NONE);

        assertThat(war.sendStorm(2)).isTrue();

        assertThat(war.storm()).isEqualTo(Storm.COMES);
        assertThat(war.warnings()).isOne();
        assertThat(WarSight.comers(war, war.plan.landing())).as("what is on its way can be told").isNotEmpty();
        assertThat(WarSight.standing(war, war.plan.landing())).isZero();
        while (war.storm() == Storm.COMES && war.second() < 600)
            war.step();
        assertThat(war.storm()).isEqualTo(Storm.BREAKS);
        assertThat(war.outcome()).as("the warning comes first").isEqualTo(War.Outcome.FOUGHT);
        while (war.outcome() == War.Outcome.FOUGHT && war.second() < 1200)
            war.step();
        assertThat(war.outcome()).isEqualTo(War.Outcome.LOST);
        assertThat(war.storm()).as("nothing is left to storm").isEqualTo(Storm.NONE);
        assertThat(war.chronicle()).noneMatch(report -> report.kind() == Report.Kind.STORM_HELD);
    }

    @Test
    void aStormGoesOnAcrossASave()
    {
        var war = war(People.FEUDAL);
        war.sendStorm(2);

        var read = War.CODEC.parse(JsonOps.INSTANCE, War.CODEC.encodeStart(JsonOps.INSTANCE, war).getOrThrow()).getOrThrow();

        assertThat(read.storm()).isEqualTo(Storm.COMES);
        assertThat(read.warnings()).isOne();
        read.step();
        assertThat(read.warnings()).as("the horn doesn't blow again").isOne();
    }

    @Test
    void whoeverLeadsThemIsToldFirst()
    {
        var war = war(People.FEUDAL);
        war.sendStorm(2);
        war.sendOutChampion(true);
        var champion = war.champion();
        champion.bound = war.plan.landing();

        assertThat(WarSight.comers(war, war.plan.landing()).getFirst().kind()).isEqualTo(champion.ranks.getFirst().troop.name());
    }
}
