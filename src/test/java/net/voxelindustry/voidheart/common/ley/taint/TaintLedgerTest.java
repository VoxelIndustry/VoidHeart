package net.voxelindustry.voidheart.common.ley.taint;

import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2DoubleMaps;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TaintLedgerTest
{
    private static final long NODE = 42;
    private static final UUID ANA  = new UUID(1, 1);
    private static final UUID BEN  = new UUID(2, 2);

    @Test
    void creditsNameTheirPlayer()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 10);
        ledger.credit(NODE, ANA, 5);
        ledger.credit(NODE, BEN, 3);

        assertThat(ledger.shares(NODE).getDouble(ANA)).isEqualTo(15);
        assertThat(ledger.shares(NODE).getDouble(BEN)).isEqualTo(3);
    }

    @Test
    void nobodyAndNothingAreNeverNamed()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, null, 10);
        ledger.credit(NODE, TaintLedger.NOBODY, 10);
        ledger.credit(NODE, ANA, 0);
        ledger.credit(NODE, ANA, -4);

        assertThat(ledger.nodes()).isEmpty();
    }

    @Test
    void healingScalesEveryShareEvenly()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 30);
        ledger.credit(NODE, BEN, 10);

        // 40 named of a node at 60, healed to 30: everyone keeps half
        ledger.rescale(NODE, 60, 30);

        assertThat(ledger.shares(NODE).getDouble(ANA)).isCloseTo(15, within(1e-9));
        assertThat(ledger.shares(NODE).getDouble(BEN)).isCloseTo(5, within(1e-9));
        assertThat(ledger.shareOf(NODE, 30, player -> true)).isCloseTo(20 / 30D, within(1e-9));
    }

    @Test
    void aWindowHealsOldAndNewAlike()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 20);
        var gained = new Object2DoubleOpenHashMap<UUID>();
        gained.put(BEN, 10);

        // 20 before, 10 gained by Ben and 10 by nobody, healed to 32: each part keeps 32 / 40
        ledger.settle(NODE, 20, gained, 20, 32);

        assertThat(ledger.shares(NODE).getDouble(ANA)).isCloseTo(16, within(1e-9));
        assertThat(ledger.shares(NODE).getDouble(BEN)).isCloseTo(8, within(1e-9));
    }

    @Test
    void namesNeverHoldMoreThanTheNode()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 80);
        ledger.credit(NODE, BEN, 40);

        ledger.cap(NODE, 100);

        double total = ledger.shares(NODE).getDouble(ANA) + ledger.shares(NODE).getDouble(BEN);
        assertThat(total).isCloseTo(100, within(1e-9));
        assertThat(ledger.shares(NODE).getDouble(ANA)).isCloseTo(2 * ledger.shares(NODE).getDouble(BEN), within(1e-9));
    }

    @Test
    void aNameHealedPastTheFloorIsForgotten()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 1.5);
        ledger.credit(NODE, BEN, 40);

        ledger.rescale(NODE, 41.5, 20.75);

        assertThat(ledger.shares(NODE).containsKey(ANA)).isFalse();
        assertThat(ledger.shares(NODE).getDouble(BEN)).isCloseTo(20, within(1e-9));
    }

    @Test
    void slowSteadyTaintingStillAddsUp()
    {
        var ledger = new TaintLedger();
        double taint = 0;
        // A small gain each window, healing a little between, never reaching the floor at first
        for (int window = 0; window < 200; window++)
        {
            var gained = new Object2DoubleOpenHashMap<UUID>();
            if (window % 3 != 0)
                gained.put(ANA, 0.05);
            double all = gained.getDouble(ANA);
            double after = (taint + all) * 0.999;
            ledger.settle(NODE, taint, gained, all, after);
            taint = after;
        }

        assertThat(ledger.shares(NODE).getDouble(ANA)).isCloseTo(taint, within(1e-6));
        assertThat(taint).isGreaterThan(TaintLedger.MIN_SHARE);
    }

    @Test
    void aCleanNodeForgetsEveryone()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 30);

        ledger.rescale(NODE, 30, 0);

        assertThat(ledger.nodes()).isEmpty();
    }

    @Test
    void splitKeepsProportionsAndNobodysPart()
    {
        var composition = new Object2DoubleOpenHashMap<UUID>(Map.of(ANA, 3D, BEN, 1D, TaintLedger.NOBODY, 4D));

        var split = TaintLedger.split(composition, 16);

        assertThat(split.getDouble(ANA)).isCloseTo(6, within(1e-9));
        assertThat(split.getDouble(BEN)).isCloseTo(2, within(1e-9));
        assertThat(split.getDouble(TaintLedger.NOBODY)).isCloseTo(8, within(1e-9));
        assertThat(TaintLedger.split(Object2DoubleMaps.emptyMap(), 16)).isEmpty();
    }

    @Test
    void shareOfCountsOnlyThePlayersAsked()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 25);
        ledger.credit(NODE, BEN, 50);

        assertThat(ledger.shareOf(NODE, 100, ANA::equals)).isCloseTo(0.25, within(1e-9));
        assertThat(ledger.shareOf(NODE, 0, ANA::equals)).isZero();
    }

    @Test
    void savesAndLoads()
    {
        var ledger = new TaintLedger();
        ledger.credit(NODE, ANA, 12.5);
        ledger.credit(-7, BEN, 3);

        var json = TaintLedger.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
        var loaded = TaintLedger.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(loaded.shares(NODE).getDouble(ANA)).isEqualTo(12.5);
        assertThat(loaded.shares(-7).getDouble(BEN)).isEqualTo(3);
    }
}
