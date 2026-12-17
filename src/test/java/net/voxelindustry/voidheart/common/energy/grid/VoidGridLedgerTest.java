package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.energy.IVoidHolder;
import net.voxelindustry.voidheart.common.energy.VoidBuffer;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VoidGridLedgerTest
{
    private static final int Y = 64;

    /**
     * Small pylons 10 blocks apart along x, each field 6 wide, so a chain links and no field covers its neighbour's machines.
     */
    private static GridLayout chain(int count)
    {
        var pylons = new java.util.ArrayList<GridLayout.Pylon>();
        for (int i = 0; i < count; i++)
            pylons.add(new GridLayout.Pylon(new BlockPos(i * 10, Y, 0), new BlockPos(i * 10, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP));
        return GridLayout.link(pylons, (a, b) -> true);
    }

    private static BlockPos near(int pylon)
    {
        return new BlockPos(pylon * 10 + 2, Y, 1);
    }

    private static VoidGridLedger ledger(GridLayout layout, Map<BlockPos, IVoidHolder> holders)
    {
        var ledger = new VoidGridLedger();
        var cover = new HashMap<BlockPos, int[]>();
        holders.keySet().forEach(pos -> cover.put(pos, layout.covering(pos)));
        ledger.setLayout(layout, cover, holders::get);
        return ledger;
    }

    @Test
    void aSourceFeedsAMachineThreePylonsAwayEveryTick()
    {
        var ledger = ledger(chain(3), Map.of());
        var source = near(0);
        var machine = near(2);

        long drawn = 0;
        long offered = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            ledger.startTick(tick);
            offered += ledger.offer(source, 30);
            drawn += ledger.draw(machine, 30);
        }

        assertThat(drawn).isEqualTo(30 * 40);
        assertThat(offered).isEqualTo(drawn);
    }

    @Test
    void theOrderMachinesAndSourcesTickInOnlyCostsTheFirstTick()
    {
        var ledger = ledger(chain(3), Map.of());
        var source = near(0);
        var machine = near(2);

        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            ledger.startTick(tick);
            drawn += ledger.draw(machine, 30);
            ledger.offer(source, 30);
        }

        assertThat(drawn).isEqualTo(30 * 39);
        // Nothing is lost: the last tick's offer waits for the machine
        assertThat(ledger.transitAt(source) + ledger.readyAt(machine)).isEqualTo(30);
    }

    @Test
    void theSmallestPylonOnThePathCapsTheChain()
    {
        var ledger = ledger(chain(3), Map.of());
        long drawn = 0;
        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(near(0), 500);
            drawn = ledger.draw(near(2), 500);
        }
        assertThat(drawn).isEqualTo(VoidGridBalance.SMALL_CAP);
    }

    @Test
    void aSourceRunsOnlyWhileSomethingTakesItsEnergy()
    {
        var ledger = ledger(chain(2), Map.of());
        long offered = 0;
        for (int tick = 1; tick <= 50; tick++)
        {
            ledger.startTick(tick);
            offered += ledger.offer(near(0), 30);
        }
        // It fills what its one pylon passes in a tick, then waits
        assertThat(offered).isEqualTo(VoidGridBalance.SMALL_CAP);
        assertThat(ledger.offer(near(0), 30)).isZero();
    }

    @Test
    void anOfferOutsideEveryFieldIsRefused()
    {
        var ledger = ledger(chain(2), Map.of());
        ledger.startTick(1);
        assertThat(ledger.offer(new BlockPos(500, Y, 500), 30)).isZero();
        assertThat(ledger.draw(new BlockPos(500, Y, 500), 30)).isZero();
    }

    @Test
    void holdersChargeFromSurplusAndCarryMachinesWhenSourcesStop()
    {
        var storage = new VoidBuffer(10_000, 64);
        var layout = chain(2);
        var ledger = ledger(layout, Map.of(near(1), storage));

        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(near(0), 50);
        }
        assertThat(storage.stored()).isEqualTo(19 * 50);

        long drawn = 0;
        for (int tick = 21; tick <= 30; tick++)
        {
            ledger.startTick(tick);
            drawn += ledger.draw(near(1), 40);
        }
        // The last offer reaches the holder first, which leaves the pylon 30 to pass that tick; then the holder carries the machine
        assertThat(drawn).isEqualTo(30 + 9 * 40);
        assertThat(storage.stored()).isEqualTo(20 * 50 - drawn);
    }

    @Test
    void surplusTransitChargesAHolderRatherThanDrainingIt()
    {
        var storage = new VoidBuffer(10_000, 64);
        storage.setStored(5_000);
        var ledger = ledger(chain(1), Map.of(near(0).east(), storage));

        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(near(0), 40);
            ledger.draw(near(0), 30);
        }
        // The 10 a tick left over charges it instead
        assertThat(storage.stored()).isGreaterThan(5_000);
    }

    @Test
    void anEstablishedDrawKeepsItsPowerWhenANewMachineStarts()
    {
        var ledger = ledger(chain(1), Map.of());
        var steady = near(0);
        var brew = near(0).north();

        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(new BlockPos(1, Y, 0), 80);
            ledger.draw(steady, 64);
        }

        long steadyGot = 0;
        long brewGot = 0;
        for (int tick = 21; tick <= 60; tick++)
        {
            ledger.startTick(tick);
            // The new machine ticks first every time
            brewGot += ledger.draw(brew, 80);
            steadyGot += ledger.draw(steady, 64);
            ledger.offer(new BlockPos(1, Y, 0), 80);
        }

        assertThat(steadyGot).isEqualTo(64 * 40);
        assertThat(brewGot).isLessThanOrEqualTo(16 * 40);
    }

    @Test
    void energyWaitingForAMachineThatStoppedGoesBackIntoTheGrid()
    {
        var storage = new VoidBuffer(10_000, 200);
        var ledger = ledger(chain(1), Map.of(near(0).east(), storage));
        var machine = near(0);
        var source = new BlockPos(1, Y, 0);

        // Asked once, delivered ahead at the next tick, then never drawn
        ledger.startTick(1);
        ledger.draw(machine, 50);
        ledger.offer(source, 50);
        ledger.startTick(2);
        assertThat(ledger.readyAt(machine)).isEqualTo(50);

        for (int tick = 3; tick < 3 + VoidGridBalance.READY_EXPIRY_TICKS + 5; tick++)
            ledger.startTick(tick);

        assertThat(ledger.readyAt(machine)).isZero();
        assertThat(storage.stored()).isEqualTo(50);
    }

    @Test
    void availableCountsWhatWaitsAndWhatCouldBeRouted()
    {
        var storage = new VoidBuffer(10_000, 64);
        storage.setStored(5_000);
        var ledger = ledger(chain(2), Map.of(near(0).east(), storage));

        ledger.startTick(1);
        ledger.offer(near(0), 30);
        assertThat(ledger.available(near(1))).isEqualTo(VoidGridBalance.SMALL_CAP);
        assertThat(ledger.draw(near(1), 30)).isEqualTo(30);
        assertThat(ledger.available(near(1))).isEqualTo(VoidGridBalance.SMALL_CAP - 30);
        assertThat(ledger.available(new BlockPos(500, Y, 0))).isZero();
    }

    @Test
    void displayAveragesThroughputArcsAndThreads()
    {
        var layout = chain(3);
        var ledger = ledger(layout, Map.of());
        ledger.takeDisplay();
        for (int tick = 1; tick <= 10; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(near(0), 40);
            ledger.draw(near(2), 40);
        }
        List<VoidGridLedger.PylonDisplay> display = ledger.takeDisplay();

        assertThat(display.get(1).throughput()).isEqualTo(40);
        var first = layout.pylons().get(0).pos();
        var last = layout.pylons().get(2).pos();
        var middle = layout.pylons().get(1).pos();
        assertThat(display.get(1).arcs()).containsEntry(last, 40L).containsEntry(first, -40L);
        assertThat(display.get(0).arcs()).containsEntry(middle, 40L);
        assertThat(display.get(2).fed()).containsEntry(near(2), 40L);
        assertThat(display.get(0).fed()).isEmpty();
    }

    /**
     * Pylons 10 apart with no arc between them; the point halfway lies in both fields.
     */
    private static GridLayout apart(int count)
    {
        var pylons = new java.util.ArrayList<GridLayout.Pylon>();
        for (int i = 0; i < count; i++)
            pylons.add(new GridLayout.Pylon(new BlockPos(i * 10, Y, 0), new BlockPos(i * 10, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP));
        return GridLayout.link(pylons, (a, b) -> false);
    }

    private static final BlockPos BETWEEN = new BlockPos(5, Y, 0);

    @Test
    void poolsOf_givenLinkedPylons_thenDrawsNearEitherShareAPool()
    {
        var ledger = ledger(chain(2), Map.of());

        assertThat(ledger.poolsOf(near(0))).isNotEmpty().isEqualTo(ledger.poolsOf(near(1)));
    }

    @Test
    void poolsOf_givenPylonsWithoutAnArc_thenDrawsNearEachNeverMeet()
    {
        var ledger = ledger(apart(2), Map.of());

        assertThat(ledger.poolsOf(near(0))).isNotEmpty().doesNotContainAnyElementsOf(ledger.poolsOf(near(1)));
    }

    @Test
    void poolsOf_givenAStoreInBothFields_thenJoinsThem()
    {
        assertThat(apart(2).covering(BETWEEN)).hasSize(2);
        var ledger = ledger(apart(2), Map.of(BETWEEN, new VoidBuffer(1_000, 100)));

        assertThat(ledger.poolsOf(near(0))).isEqualTo(ledger.poolsOf(near(1)));
    }

    @Test
    void poolsOf_givenASourceOfferingIntoBothFields_thenJoinsThem()
    {
        var ledger = ledger(apart(2), Map.of());
        ledger.startTick(1);
        ledger.offer(BETWEEN, 30);

        assertThat(ledger.poolsOf(near(0))).isEqualTo(ledger.poolsOf(near(1)));
    }

    @Test
    void poolsOf_givenTheSourceJoiningTwoGroupsDrained_thenADrawNamedBeforeStillMeetsBoth()
    {
        var ledger = ledger(apart(2), Map.of());
        ledger.startTick(1);
        ledger.offer(BETWEEN, 30);
        var before = ledger.poolsOf(near(0));

        assertThat(ledger.draw(near(1), 30)).isEqualTo(30);

        assertThat(before).containsAnyElementsOf(ledger.poolsOf(near(0))).containsAnyElementsOf(ledger.poolsOf(near(1)));
    }
    /**
     * A cell discharging in a socket: it gives at its rate and takes nothing back, charging being its own draw.
     */
    private static final class DischargingCell implements IVoidHolder
    {
        long stored;
        final long rate;

        DischargingCell(long stored, long rate)
        {
            this.stored = stored;
            this.rate = rate;
        }

        @Override
        public long stored()
        {
            return stored;
        }

        @Override
        public long capacity()
        {
            return stored;
        }

        @Override
        public long maxRate()
        {
            return rate;
        }

        @Override
        public long maxRateIn()
        {
            return 0;
        }

        @Override
        public long insert(long amount, boolean simulate)
        {
            return 0;
        }

        @Override
        public long extract(long amount, boolean simulate)
        {
            long taken = Math.clamp(Math.min(amount, rate), 0, stored);
            if (!simulate)
                stored -= taken;
            return taken;
        }
    }

    @Test
    void aSourceIsNeverStarvedByDischargingCellsOnAFullPylon()
    {
        // Two cells give more than the small pylon passes, and the machine asks for more than both
        var cells = new DischargingCell(100_000, 128);
        var ledger = ledger(chain(1), Map.of(near(0).east(), cells));
        var spike = near(0).north();

        long offered = 0;
        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            ledger.startTick(tick);
            offered += ledger.offer(spike, 40);
            drawn += ledger.draw(near(0), 200);
        }

        assertThat(offered).isEqualTo(40 * 40);
        assertThat(drawn).isEqualTo(VoidGridBalance.SMALL_CAP * 40);
        // Only the spike's last offer still waits; the cells gave just what it couldn't
        assertThat(ledger.transitAt(spike)).isEqualTo(40);
        assertThat(100_000 - cells.stored).isEqualTo(drawn - (offered - 40));
    }

    @Test
    void aPylonCountsAsFullFromAlmostItsCap()
    {
        assertThat(VoidGridLedger.saturated(192, 192)).isTrue();
        assertThat(VoidGridLedger.saturated(183, 192)).isTrue();
        assertThat(VoidGridLedger.saturated(150, 192)).isFalse();
        assertThat(VoidGridLedger.saturated(0, 0)).isFalse();
    }

    /**
     * A feed's far source, counting what was drawn from it.
     */
    private static final class Far implements java.util.function.LongUnaryOperator
    {
        long left;
        long drawn;

        Far(long left)
        {
            this.left = left;
        }

        @Override
        public long applyAsLong(long amount)
        {
            long got = Math.min(left, amount);
            left -= got;
            drawn += got;
            return got;
        }
    }

    @Test
    void aFeedPowersAMachineWithNoSourceInItsGrid()
    {
        var ledger = ledger(chain(1), Map.of());
        var far = new Far(Long.MAX_VALUE / 4);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0 }, far)));
        var machine = near(0);

        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            ledger.startTick(tick);
            drawn += ledger.draw(machine, 30);
        }

        assertThat(drawn).isEqualTo(30 * 40);
        // Nothing made or lost on the way: what was drawn far off is what the machine got, and what the feed still holds
        assertThat(far.drawn).isEqualTo(drawn + ledger.feedHeld("fold") + ledger.readyAt(machine));
    }

    @Test
    void aFeedIntoOnePylonReachesMachinesAlongItsArcs()
    {
        var ledger = ledger(chain(3), Map.of());
        var far = new Far(Long.MAX_VALUE / 4);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0 }, far)));

        long drawn = 0;
        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            drawn += ledger.draw(near(2), 50);
        }

        assertThat(drawn).isEqualTo(50 * 20);
    }

    @Test
    void joins_givenAFeedIntoOneEndOfAChain_thenADrawAtTheOtherEndIsRoutedFromIt()
    {
        var pylons = new java.util.ArrayList<>(chain(2).pylons());
        // Far off, in no arc's reach
        pylons.add(new GridLayout.Pylon(new BlockPos(200, Y, 0), new BlockPos(200, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP));
        var ledger = ledger(GridLayout.link(pylons, (a, b) -> a.bundle().distSqr(b.bundle()) < 400), Map.of());

        assertThat(ledger.joins(near(1), new int[] { 0 })).isTrue();
        assertThat(ledger.joins(new BlockPos(202, Y, 1), new int[] { 0 })).isFalse();
        assertThat(ledger.joins(new BlockPos(500, Y, 0), new int[] { 0 })).isFalse();
    }

    @Test
    void feedsRelayThroughAGridWithNoSourceOfItsOwn()
    {
        // Home has the source, the pocket only a feed from home, the base only a feed from the pocket
        var home = ledger(chain(1), Map.of());
        var pocket = ledger(chain(2), Map.of());
        var base = ledger(chain(1), Map.of());
        pocket.setFeeds(List.of(new VoidGridLedger.Feed("in", new int[] { 0 }, amount -> home.draw(near(0), amount))));
        base.setFeeds(List.of(new VoidGridLedger.Feed("out", new int[] { 0 }, amount -> pocket.draw(near(1), amount))));

        long offered = 0;
        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            home.startTick(tick);
            offered += home.offer(near(0).east(), 30);
            pocket.startTick(tick);
            base.startTick(tick);
            drawn += base.draw(near(0), 30);
        }

        // A tick or two to fill each grid on the way, then the base gets all it asks
        assertThat(drawn).isGreaterThanOrEqualTo(30 * 36);
        assertThat(drawn).isLessThanOrEqualTo(offered);
    }

    @Test
    void twoGridsFeedingEachOtherMakeNoEnergy()
    {
        var home = ledger(chain(1), Map.of());
        var pocket = ledger(chain(1), Map.of());
        var base = ledger(chain(1), Map.of());
        pocket.setFeeds(List.of(
                new VoidGridLedger.Feed("in", new int[] { 0 }, amount -> home.draw(near(0), amount)),
                new VoidGridLedger.Feed("back", new int[] { 0 }, amount -> base.draw(near(0), amount))));
        base.setFeeds(List.of(new VoidGridLedger.Feed("out", new int[] { 0 }, amount -> pocket.draw(near(0), amount))));

        long offered = 0;
        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            home.startTick(tick);
            offered += home.offer(near(0).east(), tick <= 20 ? 30 : 0);
            pocket.startTick(tick);
            base.startTick(tick);
            drawn += base.draw(near(0), 30);
        }

        assertThat(drawn).isGreaterThan(0);
        assertThat(drawn + pocket.feedHeld("in") + pocket.feedHeld("back") + base.feedHeld("out")).isLessThanOrEqualTo(offered);
    }

    @Test
    void aFeedBackOutThroughItsOwnPortalTakesNothingThatCameInThroughIt()
    {
        // Home's portal core stands by its pylon, the pocket's by its first; the pocket's second pylon opens on to the base
        var home = ledger(chain(1), Map.of());
        var pocket = ledger(chain(2), Map.of());
        var base = ledger(chain(1), Map.of());
        var homeCore = near(0);
        var pocketIn = near(0);
        var pocketOut = near(1);
        var fromHome = new long[1];
        pocket.setFeeds(List.of(new VoidGridLedger.Feed("in", new int[] { 0, 1 }, amount ->
        {
            long got = home.draw(homeCore, amount);
            fromHome[0] += got;
            return got;
        })), Map.of(pocketIn, java.util.Set.of("in")));
        home.setFeeds(List.of(new VoidGridLedger.Feed("back", new int[] { 0 }, amount -> pocket.draw(pocketIn, amount))), Map.of(homeCore, java.util.Set.of("back")));
        base.setFeeds(List.of(new VoidGridLedger.Feed("out", new int[] { 0 }, amount -> pocket.draw(pocketOut, amount))));

        long offered = 0;
        long drawn = 0;
        for (int tick = 1; tick <= 40; tick++)
        {
            home.startTick(tick);
            offered += home.offer(homeCore.east(), 30);
            pocket.startTick(tick);
            base.startTick(tick);
            drawn += base.draw(near(0), 30);
        }

        // Nothing went back home, so all the pocket drew from home was there for the base
        assertThat(home.feedHeld("back")).isZero();
        assertThat(drawn).isGreaterThanOrEqualTo(30 * 36);
        assertThat(fromHome[0]).isLessThanOrEqualTo(offered);
    }

    @Test
    void aFeedHasNoCapOfItsOwnBeyondThePylonsItReaches()
    {
        var ledger = ledger(chain(3), Map.of());
        var far = new Far(Long.MAX_VALUE / 4);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0, 1, 2 }, far)));

        long drawn = 0;
        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            for (int pylon = 0; pylon < 3; pylon++)
                drawn += ledger.draw(near(pylon), VoidGridBalance.SMALL_CAP);
        }

        // Every pylon passes all its cap, each fed straight
        assertThat(drawn).isEqualTo(3 * VoidGridBalance.SMALL_CAP * 20);
    }

    @Test
    void aFeedNothingDrawsOnTakesOnlyATicksWorthOnce()
    {
        var ledger = ledger(chain(2), Map.of());
        var far = new Far(Long.MAX_VALUE / 4);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0, 1 }, far)));

        for (int tick = 1; tick <= 40; tick++)
            ledger.startTick(tick);

        assertThat(far.drawn).isEqualTo(2 * VoidGridBalance.SMALL_CAP);
    }

    @Test
    void aFeedNeverFillsAHolder()
    {
        var storage = new VoidBuffer(10_000, 64);
        var ledger = ledger(chain(1), Map.of(near(0), storage));
        var far = new Far(Long.MAX_VALUE / 4);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0 }, far)));

        for (int tick = 1; tick <= 40; tick++)
            ledger.startTick(tick);

        assertThat(storage.stored()).isZero();
    }

    @Test
    void aFeedGivesOnlyWhatItsSourceHas()
    {
        var ledger = ledger(chain(1), Map.of());
        var far = new Far(100);
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0 }, far)));

        long drawn = 0;
        for (int tick = 1; tick <= 20; tick++)
        {
            ledger.startTick(tick);
            drawn += ledger.draw(near(0), 30);
        }

        assertThat(drawn).isEqualTo(100);
    }

    @Test
    void aFeedCountsWhatItHandedOn()
    {
        var ledger = ledger(chain(1), Map.of());
        ledger.setFeeds(List.of(new VoidGridLedger.Feed("fold", new int[] { 0 }, new Far(Long.MAX_VALUE / 4))));
        for (int tick = 1; tick <= 10; tick++)
        {
            ledger.startTick(tick);
            ledger.draw(near(0), 12);
        }

        assertThat(ledger.takeFeedTaken("fold")).isEqualTo(120);
        assertThat(ledger.takeFeedTaken("fold")).isZero();
    }

    @Test
    void pylonsJoinedByArcsAreTheGroupOfThoseCoveringAPosition()
    {
        var pylons = new java.util.ArrayList<GridLayout.Pylon>();
        for (int i = 0; i < 2; i++)
            pylons.add(new GridLayout.Pylon(new BlockPos(i * 10, Y, 0), new BlockPos(i * 10, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP));
        pylons.add(new GridLayout.Pylon(new BlockPos(500, Y, 0), new BlockPos(500, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP));
        var ledger = ledger(GridLayout.link(pylons, (a, b) -> true), Map.of());

        var joined = ledger.joinedByArcs(near(0));

        assertThat(joined.get(0)).isTrue();
        assertThat(joined.get(1)).isTrue();
        assertThat(joined.get(2)).isFalse();
    }

    @Test
    void aSourceShowsWhatTheGridTookFromItPerTick()
    {
        var ledger = ledger(chain(3), Map.of());
        var source = near(0);
        var machine = near(2);
        ledger.takeSupplied();

        for (int tick = 1; tick <= 10; tick++)
        {
            ledger.startTick(tick);
            ledger.offer(source, 30);
            ledger.draw(machine, 30);
        }

        var supplied = ledger.takeSupplied();
        assertThat(supplied).containsOnlyKeys(source);
        assertThat(supplied.get(source)).isEqualTo(30);
        assertThat(ledger.takeSupplied()).isEmpty();
    }
}
