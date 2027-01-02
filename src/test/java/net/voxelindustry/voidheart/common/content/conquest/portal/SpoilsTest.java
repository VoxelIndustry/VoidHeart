package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SpoilsTest
{
    private static final WorldPlan PLAN = WorldPlan.of(WorldSpec.of(3, WorldSize.SMALL, Land.ARID, People.WILDS));

    /** A war held at the moment its first land is steeped. */
    private static War begun()
    {
        var war = new War(PLAN, 5, 0, Past.NONE);
        war.overrun(0);
        war.pour(1e6);
        for (int second = 0; second < 3600 && yielding(war) == 0; second++)
            war.step();
        return war;
    }

    private static long yielding(War war)
    {
        return IntStream.range(0, PLAN.size()).filter(war::yields).count();
    }

    @Test
    void steepedLandPaysTenTimesOverTenMinutesAndNoMore()
    {
        var war = begun();
        assertThat(yielding(war)).isPositive().isLessThan(PLAN.size());
        var spoils = new Spoils();
        int paid = 0;
        for (int second = 1; second <= 3600; second++)
        {
            spoils.step(war);
            if (second == GateBalance.PAYS_EVERY_SECONDS - 1)
                assertThat(spoils.owing()).isEmpty();
            for (int territory : spoils.owing())
            {
                spoils.paid(territory);
                paid++;
            }
        }

        assertThat(paid).isEqualTo((int) yielding(war) * GateBalance.PAYS);
        assertThat(spoils.over(war)).isTrue();
    }

    @Test
    void hastenedItOwesWhatItHadLeftAtOnce()
    {
        var war = begun();
        var spoils = new Spoils();
        int paid = 0;
        for (int second = 1; second <= GateBalance.PAYS_EVERY_SECONDS * 3; second++)
        {
            spoils.step(war);
            for (int territory : spoils.owing())
            {
                spoils.paid(territory);
                paid++;
            }
        }
        assertThat(spoils.over(war)).isFalse();
        spoils.hasten(war);
        spoils.hasten(war);
        while (!spoils.owing().isEmpty())
        {
            spoils.paid(spoils.owing().getFirst());
            paid++;
        }
        assertThat(paid).isEqualTo((int) yielding(war) * GateBalance.PAYS);
        assertThat(spoils.over(war)).isTrue();
    }

    @Test
    void whatItsChampionLeftIsBroughtOnce()
    {
        var war = new War(PLAN, 5, 0, Past.NONE);
        war.sendOutChampion(true);
        var spoils = new Spoils();
        assertThat(spoils.championOwed(war)).isFalse();

        war.fellChampion();
        assertThat(spoils.championOwed(war)).isTrue();
        assertThat(spoils.over(war)).isFalse();

        spoils.championPaid();
        var read = Spoils.CODEC.parse(JsonOps.INSTANCE, Spoils.CODEC.encodeStart(JsonOps.INSTANCE, spoils).getOrThrow()).getOrThrow();
        assertThat(read.championOwed(war)).isFalse();
    }

    @Test
    void whatTheHoldHasNoRoomForWaits()
    {
        var war = begun();
        var spoils = new Spoils();
        for (int second = 0; second < 3600; second++)
            spoils.step(war);

        var read = Spoils.CODEC.parse(JsonOps.INSTANCE, Spoils.CODEC.encodeStart(JsonOps.INSTANCE, spoils).getOrThrow()).getOrThrow();
        assertThat(read.over(war)).isFalse();
        for (int pay = 0; pay < GateBalance.PAYS; pay++)
        {
            assertThat(read.owing()).hasSize((int) yielding(war));
            read.owing().forEach(read::paid);
        }
        read.step(war);

        assertThat(read.over(war)).isTrue();
    }
}
