package net.voxelindustry.voidheart.common.content.underway;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A Marshal's mark: set on whom it signals, passed at once to whoever strikes it, kept up while it sees whom it marked and faded once it has not for
 * {@link SecurityBalance#MARSHAL_MARK_FADE} ticks. Its reserve is called once, when its health first falls to half.
 */
class MarshalMarkTest
{
    private static final UUID ADA = new UUID(0, 1);
    private static final UUID BRAM = new UUID(0, 2);

    @Test
    void noOneIsMarkedAtFirst()
    {
        assertThat(MarshalMark.NONE.holds(0)).isFalse();
        assertThat(MarshalMark.NONE.at(100)).isEqualTo(MarshalMark.NONE);
    }

    @Test
    void signallingMarksAndTheMarkFadesOutOfSight()
    {
        var mark = MarshalMark.NONE.signalled(ADA, 100);
        assertThat(mark.marked()).isEqualTo(ADA);
        assertThat(mark.holds(100 + SecurityBalance.MARSHAL_MARK_FADE)).isTrue();
        assertThat(mark.holds(101 + SecurityBalance.MARSHAL_MARK_FADE)).isFalse();
        assertThat(mark.at(101 + SecurityBalance.MARSHAL_MARK_FADE)).isEqualTo(MarshalMark.NONE);
    }

    @Test
    void seeingWhomItMarkedKeepsTheMarkUp()
    {
        var mark = MarshalMark.NONE.signalled(ADA, 100);
        long later = 100 + SecurityBalance.MARSHAL_MARK_FADE - 1;
        mark = mark.seen(ADA, later);
        assertThat(mark.holds(later + SecurityBalance.MARSHAL_MARK_FADE)).isTrue();
        assertThat(mark.holds(later + SecurityBalance.MARSHAL_MARK_FADE + 1)).isFalse();
    }

    @Test
    void seeingSomeoneElseChangesNothing()
    {
        var mark = MarshalMark.NONE.signalled(ADA, 100);
        var seen = mark.seen(BRAM, 110);
        assertThat(seen).isEqualTo(mark);
        // Nor does seeing them once the mark has faded bring it back
        long faded = 101 + SecurityBalance.MARSHAL_MARK_FADE;
        assertThat(mark.seen(ADA, faded)).isEqualTo(MarshalMark.NONE);
    }

    @Test
    void theMarkPassesToWhoeverStrikes()
    {
        var mark = MarshalMark.NONE.signalled(ADA, 100).struck(BRAM, 120);
        assertThat(mark.marked()).isEqualTo(BRAM);
        assertThat(mark.holds(120 + SecurityBalance.MARSHAL_MARK_FADE)).isTrue();
        // A blow marks even where it signalled no one
        assertThat(MarshalMark.NONE.struck(ADA, 5).marked()).isEqualTo(ADA);
    }

    @Test
    void theReserveIsCalledOnceAtHalfHealth()
    {
        float max = SecurityBalance.MARSHAL_HEALTH;
        float half = max * SecurityBalance.MARSHAL_RESERVE_AT;
        assertThat(MarshalMark.callsReserve(max, max, false)).isFalse();
        assertThat(MarshalMark.callsReserve(half + 1, max, false)).isFalse();
        assertThat(MarshalMark.callsReserve(half, max, false)).isTrue();
        assertThat(MarshalMark.callsReserve(1, max, false)).isTrue();
        assertThat(MarshalMark.callsReserve(half, max, true)).isFalse();
        // Not from the blow that wrecks it
        assertThat(MarshalMark.callsReserve(0, max, false)).isFalse();
    }
}
