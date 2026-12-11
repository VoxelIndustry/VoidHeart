package net.voxelindustry.voidheart.common.content.underway;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A section's party: the first in finds it as it was built, each newcomer after calls a wave from its reserve until that runs out or the section is
 * secured, and nobody calls one twice. A section is only secured once what its waves stood up is wrecked too, and nothing is still owed.
 */
class UnderwayPartyTest
{
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);
    private static final int RESERVE = 3;

    @Test
    void theFirstInFindsItAsBuiltAndEachNewcomerCallsAWave()
    {
        var party = UnderwayParty.NONE;
        assertThat(party.bringsWave(FIRST, false, RESERVE)).as("the first in").isFalse();
        party = party.arrive(FIRST);
        assertThat(party.bringsWave(FIRST, false, RESERVE)).as("the first, coming back").isFalse();
        assertThat(party.bringsWave(SECOND, false, RESERVE)).as("a newcomer").isTrue();
        party = party.arrive(SECOND).called(List.of(40, 41));
        assertThat(party.waves()).isEqualTo(1);
        assertThat(party.owed()).containsExactly(40, 41);
        assertThat(party.bringsWave(SECOND, false, RESERVE)).as("the newcomer, coming back").isFalse();
        assertThat(party.bringsWave(THIRD, true, RESERVE)).as("a newcomer to a secured section").isFalse();
    }

    @Test
    void theReserveRunsOut()
    {
        var party = UnderwayParty.NONE.arrive(FIRST);
        for (int wave = 0; wave < RESERVE; wave++)
        {
            var newcomer = new UUID(1, wave);
            assertThat(party.bringsWave(newcomer, false, RESERVE)).as("newcomer %d", wave).isTrue();
            party = party.arrive(newcomer).called(List.of(100 + wave));
        }
        assertThat(party.bringsWave(new UUID(2, 0), false, RESERVE)).as("a fifth in a party").isFalse();
        assertThat(party.bringsWave(new UUID(2, 0), false, 0)).as("a section holding no reserve").isFalse();
    }

    @Test
    void whatIsOwedStandsUpOrIsWithdrawn()
    {
        var party = UnderwayParty.NONE.arrive(FIRST).arrive(SECOND).called(List.of(40, 41, 42));
        party = party.stoodUp(40).withdrawn(41);
        assertThat(party.owed()).containsExactly(42);
        assertThat(party.stood()).containsExactly(40);
        assertThat(party.stoodUp(41)).as("a withdrawn unit never stands").isEqualTo(party);
        assertThat(party.withdrawnAll().owed()).isEmpty();
        assertThat(party.withdrawnAll().stood()).containsExactly(40);
    }

    @Test
    void aSectionIsSecuredOnceItsWavesAreWrecksToo()
    {
        var state = new SectionState();
        state.destroy(0);
        state.destroy(1);
        assertThat(state.isSecured(2)).as("with no party").isTrue();

        state.party(UnderwayParty.NONE.arrive(FIRST).arrive(SECOND).called(List.of(10, 11)).stoodUp(10));
        assertThat(state.isSecured(2)).as("with a wave still to come").isFalse();
        assertThat(state.withdrawIfCleared(2)).as("what stood is not wrecked yet").isFalse();
        state.destroy(10);
        assertThat(state.withdrawIfCleared(2)).as("everything that stood is wrecked").isTrue();
        assertThat(state.party().owed()).isEmpty();
        assertThat(state.isSecured(2)).isTrue();

        var standing = new SectionState();
        standing.destroy(0);
        standing.destroy(1);
        standing.party(UnderwayParty.NONE.arrive(FIRST).arrive(SECOND).called(List.of(10)).stoodUp(10));
        assertThat(standing.isSecured(2)).as("a wave machine still standing").isFalse();
        assertThat(standing.isBlank()).isFalse();
    }

    @Test
    void aPartySurvivesSaving()
    {
        var party = new UnderwayParty(Set.of(FIRST, SECOND), 1, Set.of(42, 40), Set.of(41));
        var again = UnderwayParty.CODEC.parse(JsonOps.INSTANCE, UnderwayParty.CODEC.encodeStart(JsonOps.INSTANCE, party).getOrThrow()).getOrThrow();
        assertThat(again).isEqualTo(party);
        assertThat(UnderwayParty.CODEC.parse(JsonOps.INSTANCE, new com.google.gson.JsonObject()).getOrThrow()).isEqualTo(UnderwayParty.NONE);
        assertThat(UnderwayParty.NONE.isBlank()).isTrue();
    }
}
