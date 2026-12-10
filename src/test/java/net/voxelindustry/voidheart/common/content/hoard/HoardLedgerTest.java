package net.voxelindustry.voidheart.common.content.hoard;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.DAY;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.CANCELLED;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.CRAFTED;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.PUT;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.TOOK;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.MINUTE;
import static net.voxelindustry.voidheart.common.content.hoard.HoardLedger.PERIOD;
import static org.assertj.core.api.Assertions.assertThat;

class HoardLedgerTest
{
    private static final UUID ADA  = new UUID(0, 1);
    private static final UUID BRAN = new UUID(0, 2);
    /** A day boundary, far enough from the epoch that thirty days back is still after it. */
    private static final long NOW  = 400 * DAY;

    @Test
    void mergesAMembersMovesInOnePeriod()
    {
        var ledger = new HoardLedger<String>();
        ledger.record(NOW, ADA, PUT, "stone", 10);
        ledger.record(NOW + MINUTE, ADA, PUT, "stone", 5);
        ledger.record(NOW + 2 * MINUTE, ADA, TOOK, "stone", 3);
        ledger.record(NOW + 3 * MINUTE, BRAN, PUT, "stone", 1);

        var page = ledger.page(null, 10);
        assertThat(page).hasSize(2);
        assertThat(page.get(0).member()).isEqualTo(ADA);
        assertThat(page.get(0).lines()).containsExactly(new HoardLedger.Line<>(PUT, "stone", 15), new HoardLedger.Line<>(TOOK, "stone", 3));
        assertThat(page.get(1).member()).isEqualTo(BRAN);
    }

    @Test
    void startsAnotherEventEachPeriod()
    {
        var ledger = new HoardLedger<String>();
        ledger.record(NOW, ADA, PUT, "stone", 1);
        ledger.record(NOW + PERIOD, ADA, PUT, "stone", 1);

        var page = ledger.page(null, 10);
        assertThat(page).extracting(HoardLedger.Event::start).containsExactly(NOW + PERIOD, NOW);
    }

    @Test
    void anUndoneMoveLeavesNothing()
    {
        var ledger = new HoardLedger<String>();
        ledger.record(NOW, ADA, TOOK, "fiery", 40);
        ledger.record(NOW, ADA, TOOK, "fiery", -40);
        ledger.record(NOW, ADA, TOOK, "fiery", -5);

        assertThat(ledger.isEmpty()).isTrue();
    }

    @Test
    void mergesPeriodsPastThirtyDaysIntoWholeDays()
    {
        var ledger = new HoardLedger<String>();
        var old = NOW - 40 * DAY;
        ledger.record(old + 2 * MINUTE, ADA, PUT, "stone", 4);
        ledger.record(old + 10 * 60 * MINUTE, ADA, PUT, "stone", 6);
        ledger.record(old + 11 * 60 * MINUTE, ADA, CRAFTED, "officiant", 1);
        ledger.record(old + DAY + MINUTE, ADA, PUT, "stone", 1);
        ledger.record(NOW - 29 * DAY, ADA, PUT, "stone", 2);
        assertThat(ledger.size()).isEqualTo(5);

        assertThat(ledger.compact(NOW)).isTrue();

        var page = ledger.page(null, 10);
        assertThat(page).extracting(HoardLedger.Event::start).containsExactly(NOW - 29 * DAY, old + DAY, old);
        assertThat(page).extracting(HoardLedger.Event::day).containsExactly(false, true, true);
        assertThat(page.get(2).lines()).containsExactly(new HoardLedger.Line<>(PUT, "stone", 10), new HoardLedger.Line<>(CRAFTED, "officiant", 1));
        assertThat(ledger.compact(NOW)).isFalse();
    }

    @Test
    void recordingMergesWhatAgedPastThirtyDays()
    {
        var ledger = new HoardLedger<String>();
        ledger.record(NOW, ADA, PUT, "stone", 1);
        ledger.record(NOW + 31 * DAY, ADA, PUT, "stone", 1);

        assertThat(ledger.page(null, 10)).extracting(HoardLedger.Event::day).containsExactly(false, true);
    }

    @Test
    void pagesWalkEveryEventOnceNewestFirst()
    {
        var ledger = new HoardLedger<String>();
        for (int period = 0; period < 7; period++)
        {
            ledger.record(NOW + period * PERIOD, BRAN, PUT, "stone", 1);
            ledger.record(NOW + period * PERIOD, ADA, CANCELLED, "fold", 2);
        }

        var walked = new ArrayList<HoardLedger.Event<String>>();
        HoardLedger.Cursor cursor = null;
        while (true)
        {
            var page = ledger.page(cursor, 3);
            if (page.isEmpty())
                break;
            walked.addAll(page);
            cursor = page.getLast().cursor();
        }
        assertThat(walked).hasSize(14);
        assertThat(walked).extracting(HoardLedger.Event::cursor).doesNotHaveDuplicates();
        assertThat(walked.get(0).start()).isEqualTo(NOW + 6 * PERIOD);
        assertThat(walked).extracting(HoardLedger.Event::member).startsWith(ADA, BRAN, ADA);
    }

    @Test
    void savesAndLoadsAsItWas()
    {
        var ledger = new HoardLedger<String>();
        ledger.record(NOW - 40 * DAY, ADA, PUT, "stone", 4);
        ledger.record(NOW, BRAN, TOOK, "fiery", 9);
        ledger.compact(NOW);
        var codec = HoardLedger.codec(Codec.STRING);

        JsonElement saved = codec.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        var loaded = codec.parse(JsonOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.page(null, 10)).isEqualTo(ledger.page(null, 10));
        assertThat(loaded.page(null, 10)).extracting(HoardLedger.Event::day).containsExactly(false, true);
        assertThat(List.of(loaded.size())).containsExactly(2);
    }
}
