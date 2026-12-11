package net.voxelindustry.voidheart.common.content.hoard;

import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Covenant;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only a block's placer widens it, only to a covenant of two or more, and it opens onto that covenant's hoard only while they are still in it.
 */
class WideningTest
{
    private static final UUID PLACER   = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID MATE     = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID COVENANT = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID OTHER    = UUID.fromString("00000000-0000-0000-0000-0000000000c2");

    private static Optional<Covenant> covenant(UUID id, UUID... members)
    {
        return Optional.of(new Covenant(id, members[0], Optional.empty(), new HashSet<>(Set.of(members)), new HashSet<>()));
    }

    @Test
    void thePlacerWidensToTheirCovenant()
    {
        var outcome = Widening.decide(PLACER, PLACER, null, covenant(COVENANT, PLACER, MATE));

        assertThat(outcome.changed()).isTrue();
        assertThat(outcome.widenedTo()).isEqualTo(COVENANT);
    }

    @Test
    void aMateCannotWidenWhatThePlacerSetDown()
    {
        var outcome = Widening.decide(MATE, PLACER, null, covenant(COVENANT, PLACER, MATE));

        assertThat(outcome.refusal()).isEqualTo(Widening.Refusal.NOT_YOURS);
        assertThat(outcome.widenedTo()).isNull();
    }

    @Test
    void aMateCannotKeepAWidenedBlockForThemselves()
    {
        var outcome = Widening.decide(MATE, PLACER, COVENANT, covenant(COVENANT, PLACER, MATE));

        assertThat(outcome.refusal()).isEqualTo(Widening.Refusal.NOT_YOURS);
        assertThat(outcome.widenedTo()).isEqualTo(COVENANT);
    }

    @Test
    void aBlockWithoutAPlacerIsNobodysToWiden()
    {
        assertThat(Widening.decide(PLACER, null, null, covenant(COVENANT, PLACER, MATE)).refusal()).isEqualTo(Widening.Refusal.NOT_YOURS);
    }

    @Test
    void nothingWidensWithoutACovenantOfTwo()
    {
        assertThat(Widening.decide(PLACER, PLACER, null, Optional.empty()).refusal()).isEqualTo(Widening.Refusal.NO_COVENANT);
        // A covenant whose others have all left is a covenant of one
        assertThat(Widening.decide(PLACER, PLACER, null, covenant(COVENANT, PLACER)).refusal()).isEqualTo(Widening.Refusal.NO_COVENANT);
    }

    @Test
    void theSecondClickKeepsItForThePlacerAgainEvenAfterLeaving()
    {
        assertThat(Widening.decide(PLACER, PLACER, COVENANT, covenant(COVENANT, PLACER, MATE))).isEqualTo(new Widening.Outcome(null, null));
        assertThat(Widening.decide(PLACER, PLACER, COVENANT, Optional.empty())).isEqualTo(new Widening.Outcome(null, null));
    }

    @Test
    void aKeptBlockOpensOntoItsPlacersOwnHoard()
    {
        assertThat(Widening.keyOf(PLACER, null, Optional.empty())).contains(HoardKey.personal(PLACER));
        assertThat(Widening.keyOf(null, null, Optional.empty())).isEmpty();
    }

    @Test
    void aWidenedBlockOpensOntoTheCovenantOnlyWhileItsPlacerBelongs()
    {
        assertThat(Widening.keyOf(PLACER, COVENANT, covenant(COVENANT, PLACER, MATE))).contains(HoardKey.covenant(COVENANT));
        // Left, or gone over to another covenant: it lends nothing, to either
        assertThat(Widening.keyOf(PLACER, COVENANT, Optional.empty())).isEmpty();
        assertThat(Widening.keyOf(PLACER, COVENANT, covenant(OTHER, PLACER, MATE))).isEmpty();
    }
}
