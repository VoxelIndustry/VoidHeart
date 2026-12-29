package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BreachClosingTest
{
    @Test
    void aBlowHitsAsHardAsTheWeaponHasRecovered()
    {
        assertThat(BreachClosing.blow(8, 1)).isCloseTo(8, within(1e-5F));
        assertThat(BreachClosing.blow(8, 0)).isCloseTo(1.6F, within(1e-5F));
        assertThat(BreachClosing.blow(8, 0.5F)).isCloseTo(8 * (0.2F + 0.25F * 0.8F), within(1e-5F));
        assertThat(BreachClosing.blow(0, 1)).isZero();
        assertThat(BreachClosing.blow(Double.NaN, 1)).isZero();
        assertThat(BreachClosing.blow(8, 3)).isCloseTo(8, within(1e-5F));
    }

    @Test
    void aNetheriteSwordBreaksARibInAboutFifteenBlows()
    {
        // Netherite sword: 8 attack damage at full recovery
        int blows = (int) Math.ceil(InvasionBalance.RIB_HEALTH / BreachClosing.blow(8, 1));
        assertThat(blows).isBetween(12, 20);
    }

    @Test
    void theSutureCostsARibsWorthEachAndOneForNone()
    {
        assertThat(BreachClosing.sutureCost(0)).isEqualTo(InvasionBalance.SUTURE_PER_RIB);
        assertThat(BreachClosing.sutureCost(1)).isEqualTo(InvasionBalance.SUTURE_PER_RIB);
        assertThat(BreachClosing.sutureCost(InvasionBalance.RIBS)).isEqualTo(InvasionBalance.SUTURE_PER_RIB * InvasionBalance.RIBS);
    }

    @Test
    void onlyTheRibsGrownCountAsDown()
    {
        assertThat(BreachClosing.allDown(0, 0)).isTrue();
        assertThat(BreachClosing.allDown(3, 0b011)).isFalse();
        assertThat(BreachClosing.allDown(3, 0b111)).isTrue();
        // A bit past the ribs grown is no rib of this breach
        assertThat(BreachClosing.broken(2, 0b100)).isZero();
        assertThat(BreachClosing.allDown(2, 0b101)).isFalse();
        assertThat(BreachClosing.firstBroken(4, 0b1100)).isEqualTo(2);
        assertThat(BreachClosing.firstBroken(4, 0)).isEqualTo(-1);
        assertThat(BreachClosing.firstBroken(2, 0b100)).isEqualTo(-1);
    }

    @Test
    void itDrawsShutOnlyWithEveryRibDownAndTheSuturePaid()
    {
        int cost = BreachClosing.sutureCost(3);
        assertThat(BreachClosing.sutured(3, 0b111, cost)).isTrue();
        assertThat(BreachClosing.sutured(3, 0b111, cost - 1)).isFalse();
        assertThat(BreachClosing.sutured(3, 0b101, cost)).isFalse();
        assertThat(BreachClosing.sutured(0, 0, InvasionBalance.SUTURE_PER_RIB)).isTrue();
    }

    @Test
    void itMendsOnlyOnceLeftAlone()
    {
        assertThat(BreachClosing.quiet(1000, Long.MIN_VALUE)).isTrue();
        assertThat(BreachClosing.quiet(1000, 1000 - InvasionBalance.RIB_REGROW_TICKS + 1)).isFalse();
        assertThat(BreachClosing.quiet(1000, 1000 - InvasionBalance.RIB_REGROW_TICKS)).isTrue();
    }

    @Test
    void theTearNarrowsAsTheSutureIsPaidThenShuts()
    {
        assertThat(BreachClosing.narrowing(0, 0)).isEqualTo(1);
        assertThat(BreachClosing.narrowing(1, 0)).isBetween(0.2F, 0.6F);
        assertThat(BreachClosing.narrowing(0.5F, 0)).isBetween(BreachClosing.narrowing(1, 0), 1F);
        assertThat(BreachClosing.narrowing(1, 1)).isZero();
        assertThat(BreachClosing.narrowing(2, -1)).isEqualTo(BreachClosing.narrowing(1, 0));
    }

    @Test
    void aScarHoldsTaintAtItsFloor()
    {
        assertThat(BreachClosing.floored(10, true)).isEqualTo(InvasionBalance.SCAR_TAINT_FLOOR);
        assertThat(BreachClosing.floored(70, true)).isEqualTo(70);
        assertThat(BreachClosing.floored(10, false)).isEqualTo(10);
        assertThat(BreachClosing.taintFloor(false)).isZero();
    }

    @Test
    void aScarredNodeBreaksWeakerEachTime()
    {
        assertThat(BreachClosing.rebreakMass(840)).isEqualTo(840 * InvasionBalance.REBREAK_MASS_SHARE);
        assertThat(BreachClosing.rebreakMass(Double.NaN)).isZero();
        assertThat(BreachClosing.rebreakRibs(InvasionBalance.RIBS)).isEqualTo(InvasionBalance.RIBS - 1);
        assertThat(BreachClosing.rebreakRibs(1)).isEqualTo(1);
        assertThat(BreachClosing.rebreakRibs(0)).isEqualTo(1);
    }

    @Test
    void aRibBreaksOnceHarmedPastItsHealthAndStaysBroken()
    {
        var siege = new BreachSiege();
        assertThat(siege.harm(2, InvasionBalance.RIB_HEALTH - 1, InvasionBalance.RIB_HEALTH)).isFalse();
        assertThat(siege.isBroken(2)).isFalse();
        assertThat(siege.harm(2, 1, InvasionBalance.RIB_HEALTH)).isTrue();
        siege.breakRib(2);
        assertThat(siege.isBroken(2)).isTrue();
        assertThat(siege.harm(2)).isZero();
        // What stands of a broken rib, partway regrown, still takes blows
        assertThat(siege.harm(2, 5, 10)).isFalse();
        assertThat(siege.harm(2, 5, 10)).isTrue();
        siege.harm(0, 10, InvasionBalance.RIB_HEALTH);
        siege.mend();
        assertThat(siege.harm(0)).isZero();
        siege.regrown(2);
        assertThat(siege.isBroken(2)).isFalse();
        assertThat(siege.harm(-1, 5, InvasionBalance.RIB_HEALTH)).isFalse();
        assertThat(siege.harm(InvasionBalance.RIBS, 5, InvasionBalance.RIB_HEALTH)).isFalse();
    }

    @Test
    void theNextRibMayStandOnlyWhileTheBreachMayGrowIt()
    {
        var breach = Breach.broken(12, 0, 0, 0, 1);
        breach.siege().setMaxRibs(2);
        assertThat(BreachRibs.mayStand(breach)).isEqualTo(1);
        breach.finishRib();
        assertThat(BreachRibs.mayStand(breach)).isEqualTo(2);
        // Grown all it may, what stands where a third would rise is its spire's
        breach.finishRib();
        assertThat(BreachRibs.mayStand(breach)).isEqualTo(2);
    }

    @Test
    void theRisingRibHoldsOnlyTheBlocksItHasLaid()
    {
        var breach = Breach.broken(12, 0, 0, 0, 1);
        breach.finishRib();
        var blocks = BreachShapes.rib(breach, 1);
        var last = blocks.getLast();
        assertThat(BreachRibs.laidByRising(breach, last.dx(), last.dy(), last.dz())).isFalse();
        breach.setRibBlocks(blocks.size() - 1);
        assertThat(BreachRibs.laidByRising(breach, last.dx(), last.dy(), last.dz())).isFalse();
        breach.setRibBlocks(blocks.size());
        assertThat(BreachRibs.laidByRising(breach, last.dx(), last.dy(), last.dz())).isTrue();
    }

    @Test
    void aRibPartlyStandingBearsAsMuchHarmAsStandsOfIt()
    {
        assertThat(BreachClosing.partialHealth(0, 80)).isZero();
        assertThat(BreachClosing.partialHealth(20, 80)).isEqualTo(InvasionBalance.RIB_HEALTH / 4);
        assertThat(BreachClosing.partialHealth(80, 80)).isEqualTo(InvasionBalance.RIB_HEALTH);
        assertThat(BreachClosing.partialHealth(5, 0)).isZero();
    }

    @Test
    void theFleshDiesBackFromItsMiddleOutward()
    {
        int[] ring = BreachWithering.ring(10);
        assertThat(ring[0]).isZero();
        assertThat(ring[1]).isZero();
        int last = 0;
        for (int i = 0; i < ring.length / 2; i++)
        {
            int distance = ring[i * 2] * ring[i * 2] + ring[i * 2 + 1] * ring[i * 2 + 1];
            assertThat(distance).isGreaterThanOrEqualTo(last).isLessThanOrEqualTo(100);
            last = distance;
        }
        assertThat(ring.length / 2).isCloseTo((int) Math.round(Math.PI * 100), within(30));
    }

    @Test
    void standingRibsLeakContravoidOnlyWhileLeftAloneAndUnsutured()
    {
        assertThat(BreachClosing.leakPerSecond(4, 0, 0, true)).isEqualTo(4 * InvasionBalance.LEAK_PER_RIB);
        // A broken rib breathes no more
        assertThat(BreachClosing.leakPerSecond(4, 0b0101, 0, true)).isEqualTo(2 * InvasionBalance.LEAK_PER_RIB);
        assertThat(BreachClosing.leakPerSecond(0, 0, 0, true)).isZero();
        // Under siege it holds its breath, and once its suture has been fed it leaks no more, so it never pays its own suture
        assertThat(BreachClosing.leakPerSecond(4, 0, 0, false)).isZero();
        assertThat(BreachClosing.leakPerSecond(4, 0, 1, true)).isZero();
        // An hour of leak pays about the suture of the ribs it had
        for (int ribs = 1; ribs <= InvasionBalance.RIBS; ribs++)
            assertThat(BreachClosing.sutureCost(ribs) / BreachClosing.leakPerSecond(ribs, 0, 0, true)).isGreaterThanOrEqualTo(3600);
    }
}
