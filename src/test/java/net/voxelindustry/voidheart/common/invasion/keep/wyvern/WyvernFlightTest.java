package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernTactics.Move;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WyvernFlightTest
{
    private static final Vec3 KEEP = new Vec3(100, 64, -40);

    @Test
    void itPatrolsRoundItsKeepWithinItsRingAndReach()
    {
        for (long seed : new long[] { 1, 77, 9_000_001 })
        {
            double nearest = Double.MAX_VALUE, furthest = 0;
            for (long time = 0; time < 40_000; time += 37)
            {
                var at = WyvernFlight.patrol(KEEP, seed, time);
                double across = Math.hypot(at.x - KEEP.x, at.z - KEEP.z);
                nearest = Math.min(nearest, across);
                furthest = Math.max(furthest, across);
                assertThat(at.y - KEEP.y).isBetween(WyvernBalance.PATROL_HEIGHT - WyvernFlight.PATROL_BOB, WyvernBalance.PATROL_HEIGHT + WyvernFlight.PATROL_BOB);
                assertThat(WyvernFlight.inReach(KEEP, at)).isTrue();
            }
            assertThat(nearest).isLessThan(WyvernBalance.PATROL_NEAR + 5);
            assertThat(furthest).isGreaterThan(WyvernBalance.PATROL_FAR - 5);
        }
    }

    @Test
    void itsPatrolMovesOnSmoothlyTickByTick()
    {
        for (long time = 0; time < 20_000; time++)
            assertThat(WyvernFlight.patrol(KEEP, 5, time + 1).distanceTo(WyvernFlight.patrol(KEEP, 5, time))).isLessThan(WyvernBalance.PATROL_SPEED);
    }

    @Test
    void aStrafingRunPassesOverItsFoeAndItsFireSweepsThroughThem()
    {
        var foe = new Vec3(10, 70, 10);
        var run = WyvernFlight.strafe(foe, new Vec3(60, 100, 30));
        assertThat(run.start().y).isEqualTo(foe.y + WyvernBalance.BREATH_HEIGHT);
        assertThat(run.end().y).isEqualTo(foe.y + WyvernBalance.BREATH_HEIGHT);
        // Comes from the side it flies at now
        assertThat(run.start().distanceTo(new Vec3(60, 100, 30))).isLessThan(run.end().distanceTo(new Vec3(60, 100, 30)));
        // Its fire lands behind the foe at the start of the run and past them by the end, so it crosses them on the way
        var heading = run.heading();
        var first = WyvernFlight.breathAim(run.start(), heading, foe.y).subtract(foe);
        var last = WyvernFlight.breathAim(run.end(), heading, foe.y).subtract(foe);
        assertThat(first.dot(heading)).isNegative();
        assertThat(last.dot(heading)).isPositive();
        // Over the ground, the line the fire sweeps passes through the foe
        var aim = WyvernFlight.breathAim(run.start(), heading, foe.y);
        var flatHeading = new Vec3(heading.x, 0, heading.z).normalize();
        var off = foe.subtract(aim);
        assertThat(off.subtract(flatHeading.scale(off.dot(flatHeading))).length()).isCloseTo(0, within(1e-6));
    }

    @Test
    void itsFireReachesTheGroundFromItsRun()
    {
        double drop = WyvernBalance.BREATH_HEIGHT;
        assertThat(Math.hypot(drop, WyvernBalance.BREATH_AHEAD)).isLessThan(WyvernBalance.BREATH_RANGE);
    }

    @Test
    void aLancePassFliesLowEnoughForTheRidersLanceToReach()
    {
        var foe = new Vec3(-4, 64, 3);
        var run = WyvernFlight.lance(foe, new Vec3(-40, 90, 3));
        assertThat(run.start().y - foe.y).isCloseTo(WyvernBalance.LANCE_HEIGHT, within(1e-9));
        assertThat(WyvernBalance.LANCE_HEIGHT).isLessThan(WyvernBalance.LANCE_REACH + 0.5);
        assertThat(run.heading().x).isCloseTo(1, within(1e-6));
    }

    @Test
    void aCatchIsCarriedHighAndTowardTheKeep()
    {
        var seized = new Vec3(160, 70, -40);
        var drop = WyvernFlight.dropPoint(seized, KEEP);
        assertThat(drop.y).isEqualTo(seized.y + WyvernBalance.DROP_HEIGHT);
        assertThat(Math.hypot(drop.x - KEEP.x, drop.z - KEEP.z)).isCloseTo(60 - WyvernBalance.CARRY_TOWARD, within(1e-6));
        // Seized over the keep itself, it carries it straight up
        var over = WyvernFlight.dropPoint(KEEP.add(2, 0, 0), KEEP);
        assertThat(over.x).isCloseTo(KEEP.x, within(1e-6));
    }

    @Test
    void downedItSpiralsAndFallsFasterToALimit()
    {
        var motion = new Vec3(0.5, 0, 0);
        double lastFall = 0;
        for (int tick = 0; tick < 200; tick++)
        {
            var next = WyvernFlight.crash(motion, tick);
            assertThat(-next.y).isGreaterThanOrEqualTo(lastFall).isLessThanOrEqualTo(WyvernBalance.CRASH_FALL_MOST);
            double turned = Math.atan2(next.z, next.x) - Math.atan2(motion.z, motion.x);
            assertThat(Math.abs(Math.IEEEremainder(turned, Math.PI * 2))).isCloseTo(WyvernBalance.CRASH_TURN, within(1e-6));
            lastFall = -next.y;
            motion = next;
        }
        assertThat(lastFall).isEqualTo(WyvernBalance.CRASH_FALL_MOST);
    }

    @Test
    void itPicksOnlyThePassesOpenToIt()
    {
        for (double roll = 0; roll <= 1; roll += 0.01)
        {
            assertThat(WyvernTactics.choose(false, false, true, null, roll)).isEqualTo(Move.BREATH);
            assertThat(WyvernTactics.choose(true, false, false, Move.BREATH, roll)).isEqualTo(Move.BREATH);
            assertThat(WyvernTactics.choose(false, true, true, null, roll)).isNotEqualTo(Move.LANCE);
            assertThat(WyvernTactics.choose(true, true, true, Move.SNATCH, roll)).isNotEqualTo(Move.SNATCH);
        }
    }

    @Test
    void everyPassComesUpWithEverythingOpen()
    {
        var seen = EnumSet.noneOf(Move.class);
        for (double roll = 0; roll <= 1; roll += 0.01)
            seen.add(WyvernTactics.choose(true, true, true, null, roll));
        assertThat(seen).containsExactlyInAnyOrder(Move.values());
    }
}
