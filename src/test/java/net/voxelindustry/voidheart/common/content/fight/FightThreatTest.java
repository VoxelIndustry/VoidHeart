package net.voxelindustry.voidheart.common.content.fight;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.fight.FightThreat.MIN_HOLD;
import static net.voxelindustry.voidheart.common.content.fight.FightThreat.WINDOW;
import static org.assertj.core.api.Assertions.assertThat;

class FightThreatTest
{
    private final UUID ada  = UUID.randomUUID();
    private final UUID ben  = UUID.randomUUID();
    private final UUID cleo = UUID.randomUUID();

    private final FightThreat threat = new FightThreat();

    @Test
    void withoutBlowsItGoesAfterTheFirstCandidate()
    {
        assertThat(threat.choose(List.of(ada, ben), 0)).isEqualTo(ada);
        assertThat(threat.choose(List.of(), 1)).isNull();
    }

    @Test
    void threatIsTheDamageDealtOverTheWindow()
    {
        threat.add(ada, 4, 0);
        threat.add(ada, 6, 10);
        assertThat(threat.threatOf(ada, 10)).isEqualTo(10);
        assertThat(threat.threatOf(ada, WINDOW + 5)).as("the first blow has faded").isEqualTo(6);
        assertThat(threat.threatOf(ada, WINDOW + 11)).isZero();
    }

    @Test
    void huggingItDoesNotDrawItFromWhoeverHurtsIt()
    {
        // Ben stands nearest, first among the candidates, but ada does the damage
        threat.add(ada, 10, 0);
        assertThat(threat.choose(List.of(ben, ada), 0)).isEqualTo(ada);
        assertThat(threat.choose(List.of(ben, ada), MIN_HOLD * 2)).isEqualTo(ada);
    }

    @Test
    void itHoldsItsTargetForAWhile()
    {
        threat.add(ada, 5, 0);
        assertThat(threat.choose(List.of(ada, ben), 0)).isEqualTo(ada);
        threat.add(ben, 50, 1);
        assertThat(threat.choose(List.of(ada, ben), MIN_HOLD - 1)).as("held").isEqualTo(ada);
        assertThat(threat.choose(List.of(ada, ben), MIN_HOLD)).as("ben's threat beats ada's").isEqualTo(ben);
    }

    @Test
    void itOnlyTurnsForThreatBeyondTheMargin()
    {
        threat.add(ada, 10, 0);
        threat.choose(List.of(ada, ben), 0);
        threat.add(ben, 12, 1);
        assertThat(threat.choose(List.of(ada, ben), MIN_HOLD)).as("12 doesn't beat 10 by 30%").isEqualTo(ada);
        threat.add(ben, 2, 2);
        assertThat(threat.choose(List.of(ada, ben), MIN_HOLD + 1)).as("14 does").isEqualTo(ben);
        assertThat(threat.choose(List.of(ada, ben), MIN_HOLD + 2)).as("and holds ben").isEqualTo(ben);
    }

    @Test
    void aTargetThatLeavesIsDroppedAtOnce()
    {
        threat.add(ada, 10, 0);
        threat.choose(List.of(ada, ben, cleo), 0);
        threat.add(cleo, 1, 1);
        assertThat(threat.choose(List.of(ben, cleo), 2)).as("ada left; cleo hurt it, ben didn't").isEqualTo(cleo);
    }

    @Test
    void onceNobodysBlowsCountItGoesBackToTheFirstCandidate()
    {
        threat.add(ada, 10, 0);
        threat.choose(List.of(ben, ada), 0);
        assertThat(threat.choose(List.of(ben, ada), WINDOW + MIN_HOLD)).isEqualTo(ben);
    }

    @Test
    void withoutBlowsItFollowsTheFirstCandidateAtOnce()
    {
        assertThat(threat.choose(List.of(ada, ben), 0)).isEqualTo(ada);
        assertThat(threat.choose(List.of(ben, ada), 1)).as("ben came nearest, and no hold keeps it on ada").isEqualTo(ben);
    }

    @Test
    void resetForgetsEverything()
    {
        threat.add(ada, 10, 0);
        threat.choose(List.of(ben, ada), 0);
        threat.reset();
        assertThat(threat.current()).isNull();
        assertThat(threat.threatOf(ada, 1)).isZero();
        assertThat(threat.choose(List.of(ben, ada), 1)).isEqualTo(ben);
    }
}
