package net.voxelindustry.voidheart.common.content.fight;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FightPartyTest
{
    private final UUID ada  = UUID.randomUUID();
    private final UUID ben  = UUID.randomUUID();
    private final UUID cleo = UUID.randomUUID();

    private final FightParty party = new FightParty();

    @Test
    void aBossNobodyFoughtStandsUpToOnePlayer()
    {
        assertThat(party.size()).isEqualTo(1);
        assertThat(party.quietAt(0)).isFalse();
        assertThat(FightParty.healthMultiplier(party.size(), 0.5)).isEqualTo(1);
    }

    @Test
    void thePartyGrowsWithEachPlayerEngagedAtOnce()
    {
        assertThat(party.engage(ada, 0)).as("the first player is a party of one").isTrue();
        assertThat(party.engage(ada, 20)).as("the same player again changes nothing").isFalse();
        assertThat(party.engage(ben, 40)).isTrue();
        assertThat(party.engage(cleo, 60)).isTrue();

        assertThat(party.size()).isEqualTo(3);
        assertThat(party.participants()).containsExactlyInAnyOrder(ada, ben, cleo);
    }

    @Test
    void playersTakingTurnsAfterTheWindowNeverCountTogether()
    {
        party.engage(ada, 0);
        party.engage(ben, FightParty.ENGAGE_WINDOW + 1);

        assertThat(party.size()).as("Ada had stepped out before Ben came in").isEqualTo(1);
        assertThat(party.participants()).as("both still took part").containsExactlyInAnyOrder(ada, ben);
    }

    @Test
    void thePartyNeverShrinksWhileTheFightLasts()
    {
        party.engage(ada, 0);
        party.engage(ben, 0);

        // Ben steps back and only Ada fights on, long after
        party.engage(ada, FightParty.ENGAGE_WINDOW * 3);

        assertThat(party.size()).isEqualTo(2);
    }

    @Test
    void aQuietFightIsOverOnceReset()
    {
        party.engage(ada, 0);
        party.engage(ben, 0);
        assertThat(party.quietAt(FightParty.ENGAGE_WINDOW)).isFalse();
        assertThat(party.quietAt(FightParty.ENGAGE_WINDOW + 1)).isTrue();

        party.reset();

        assertThat(party.size()).isEqualTo(1);
        assertThat(party.participants()).isEmpty();
        assertThat(party.quietAt(FightParty.ENGAGE_WINDOW + 1)).as("nothing left to be quiet about").isFalse();
    }

    @Test
    void healthGrowsByAShareForEachPlayerPastTheFirst()
    {
        assertThat(FightParty.healthMultiplier(1, 0.5)).isEqualTo(1);
        assertThat(FightParty.healthMultiplier(2, 0.5)).isEqualTo(1.5);
        assertThat(FightParty.healthMultiplier(4, 0.5)).isCloseTo(2.5, within(1e-9));
        assertThat(FightParty.healthMultiplier(0, 0.5)).as("nobody counts as one").isEqualTo(1);
    }

    @Test
    void survivesASaveAndLoad()
    {
        party.engage(ada, 10);
        party.engage(ben, 20);

        var saved = FightParty.CODEC.encodeStart(JsonOps.INSTANCE, party).getOrThrow();
        var loaded = FightParty.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.size()).isEqualTo(2);
        assertThat(loaded.participants()).containsExactlyInAnyOrder(ada, ben);
        assertThat(loaded.activeAt(30)).isEqualTo(2);
    }

    @Test
    void eachResetStartsANewFight()
    {
        int first = party.fight();
        party.engage(ada, 0);
        party.reset();
        assertThat(party.fight()).isEqualTo(first + 1);
        var copy = new FightParty();
        copy.copyFrom(FightParty.CODEC.parse(JsonOps.INSTANCE, FightParty.CODEC.encodeStart(JsonOps.INSTANCE, party).getOrThrow()).getOrThrow());
        assertThat(copy.fight()).as("saved with it").isEqualTo(first + 1);
    }

    @Test
    void engagedAtListsWhoFoughtWithinTheWindow()
    {
        party.engage(ada, 0);
        party.engage(ben, 100);
        assertThat(party.engagedAt(100)).containsExactlyInAnyOrder(ada, ben);
        assertThat(party.engagedAt(FightParty.ENGAGE_WINDOW + 1)).containsExactly(ben);
        assertThat(party.engagedAt(FightParty.ENGAGE_WINDOW + 101)).isEmpty();
    }
}
