package net.voxelindustry.voidheart.common.content.fight;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.fight.RewardClaims.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RewardClaimsTest
{
    private final UUID ada  = UUID.randomUUID();
    private final UUID ben  = UUID.randomUUID();
    private final UUID cleo = UUID.randomUUID();

    @Test
    void eachParticipantTakesTheirOwnShareFirst()
    {
        var claims = RewardClaims.NONE.with(Set.of(ada, ben));
        assertThat(claims.check(ada)).isEqualTo(Outcome.GIVEN);
        assertThat(claims.ownerOfNext(ada)).contains(ada);
        assertThat(claims.ownerOfNext(ben)).contains(ben);
        claims = claims.claim(ada);
        assertThat(claims.left()).as("ben's is still there").isTrue();
        assertThat(claims.ownerOfNext(ben)).contains(ben);
        claims = claims.claim(ben);
        assertThat(claims.left()).isFalse();
        assertThat(claims.check(ada)).isEqualTo(Outcome.CLAIMED);
    }

    @Test
    void aParticipantCarriesAnAbsentMatesShareOnceTheirOwnIsTaken()
    {
        var claims = RewardClaims.NONE.with(Set.of(ada, ben)).claim(ada);
        assertThat(claims.check(ada)).isEqualTo(Outcome.GIVEN);
        assertThat(claims.ownerOfNext(ada)).contains(ben);
        claims = claims.claim(ada);
        assertThat(claims.claimed()).containsExactlyInAnyOrder(ada, ben);
        assertThat(claims.check(ben)).isEqualTo(Outcome.CLAIMED);
    }

    @Test
    void someoneWhoTookNoPartGetsNothing()
    {
        var claims = RewardClaims.NONE.with(Set.of(ada));
        assertThat(claims.check(cleo)).isEqualTo(Outcome.STRANGER);
        assertThat(claims.claim(ada).check(cleo)).as("nor once the rest have taken theirs").isEqualTo(Outcome.STRANGER);
    }

    @Test
    void aRewardNoOneEarnedByNameGoesOnceToWhoeverComesFirst()
    {
        assertThat(RewardClaims.NONE.left()).isTrue();
        assertThat(RewardClaims.NONE.check(cleo)).isEqualTo(Outcome.GIVEN);
        var taken = RewardClaims.NONE.claim(cleo);
        assertThat(taken.left()).isFalse();
        assertThat(taken.check(ada)).isEqualTo(Outcome.SPENT);
    }

    @Test
    void moreParticipantsJoinThoseRecorded()
    {
        var claims = RewardClaims.NONE.with(Set.of(ada)).claim(ada).with(Set.of(ben));
        assertThat(claims.participants()).containsExactlyInAnyOrder(ada, ben);
        assertThat(claims.ownerOfNext(ada)).contains(ben);
        assertThat(claims.ownerOfNext(ben)).contains(ben);
    }

    @Test
    void claimsSurviveASaveAndReload()
    {
        var claims = RewardClaims.NONE.with(Set.of(ada, ben)).claim(ben);
        var json = RewardClaims.CODEC.encodeStart(JsonOps.INSTANCE, claims).getOrThrow();
        assertThat(RewardClaims.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()).isEqualTo(claims);
    }
}
