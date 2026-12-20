package net.voxelindustry.voidheart.common.content.trawler.visitation;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VisitationLedgerTest
{
    private static final DungeonAddress OPEN   = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.CATHEDRAL, 2, 0);
    private static final DungeonAddress CLOSED = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, 1, 3);

    @Test
    void anAnchorIsToldItsHeadFellOnce()
    {
        var ledger = new VisitationLedger();
        var anchor = UUID.randomUUID();
        ledger.slainAway(anchor, OPEN);

        assertThat(ledger.takeSlain(UUID.randomUUID())).isFalse();
        assertThat(ledger.takeSlain(anchor)).isTrue();
        assertThat(ledger.takeSlain(anchor)).isFalse();
        assertThat(ledger.isEmpty()).isTrue();
    }

    @Test
    void aMawWithersOnce()
    {
        var ledger = new VisitationLedger();
        var maw = UUID.randomUUID();
        ledger.wither(maw, OPEN);

        assertThat(ledger.takeSlain(maw)).isFalse();
        assertThat(ledger.takeWithering(maw)).isTrue();
        assertThat(ledger.takeWithering(maw)).isFalse();
    }

    @Test
    void whatWasLeftInAClosedBubbleIsForgotten()
    {
        var ledger = new VisitationLedger();
        var kept = UUID.randomUUID();
        var forgotten = UUID.randomUUID();
        var maw = UUID.randomUUID();
        ledger.slainAway(kept, OPEN);
        ledger.slainAway(forgotten, CLOSED);
        ledger.wither(maw, CLOSED);

        ledger.forgetClosed(OPEN::equals);

        assertThat(ledger.takeSlain(forgotten)).isFalse();
        assertThat(ledger.takeWithering(maw)).isFalse();
        assertThat(ledger.takeSlain(kept)).isTrue();
    }

    @Test
    void itKeepsAcrossASave()
    {
        var ledger = new VisitationLedger();
        var anchor = UUID.randomUUID();
        var maw = UUID.randomUUID();
        ledger.slainAway(anchor, OPEN);
        ledger.wither(maw, CLOSED);

        var saved = VisitationLedger.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        var loaded = VisitationLedger.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.takeSlain(anchor)).isTrue();
        assertThat(loaded.takeWithering(maw)).isTrue();
        assertThat(loaded.isEmpty()).isTrue();
    }
}
