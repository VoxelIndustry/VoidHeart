package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FerrymanPatternTest
{
    @Test
    void bearingsTurnFromAheadTowardItsRight()
    {
        // Facing south, along +z: its right is west
        assertThat(FerrymanPattern.bearing(0, 3, 0)).isCloseTo(0, within(1.0E-6));
        assertThat(FerrymanPattern.bearing(-3, 0, 0)).isCloseTo(Mth.HALF_PI, within(1.0E-6));
        assertThat(FerrymanPattern.bearing(3, 0, 0)).isCloseTo(-Mth.HALF_PI, within(1.0E-6));
        assertThat(Math.abs(FerrymanPattern.bearing(0, -3, 0))).isCloseTo(Math.PI, within(1.0E-6));
        // Facing west, along -x: its right is north
        assertThat(FerrymanPattern.bearing(-3, 0, 90)).isCloseTo(0, within(1.0E-6));
        assertThat(FerrymanPattern.bearing(0, -3, 90)).isCloseTo(Mth.HALF_PI, within(1.0E-6));
    }

    @Test
    void theOarSweepsFromBehindItsRightRoundThroughAheadToItsLeft()
    {
        assertThat(FerrymanPattern.DRAWN).as("it starts behind its right").isGreaterThan(Mth.HALF_PI);
        assertThat(FerrymanPattern.SWEPT).as("and ends to its left").isLessThan(-1);
        float start = FerrymanPattern.swingBearing(Pilgrim.TELEGRAPH, 1);
        float end = FerrymanPattern.swingBearing(Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS, 1);
        assertThat(start).isCloseTo(FerrymanPattern.DRAWN, within(1.0E-5F));
        assertThat(end).isCloseTo(FerrymanPattern.SWEPT, within(1.0E-5F));
        assertThat(FerrymanPattern.swingBearing(Pilgrim.TELEGRAPH - 1, 1)).as("not before the telegraph ends").isNaN();
        assertThat(FerrymanPattern.swingBearing(Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS + 1, 1)).as("nor after one swing").isNaN();

        // A player ahead or to either side within its arc is passed by some tick of the swing
        for (double target : new double[] { 0, Mth.HALF_PI, -Mth.HALF_PI, 2.1, -1.35 })
        {
            boolean passed = false;
            for (int tick = Pilgrim.TELEGRAPH + 1; tick <= Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS; tick++)
                passed |= FerrymanPattern.between(target, FerrymanPattern.swingBearing(tick - 1, 1), FerrymanPattern.swingBearing(tick, 1));
            assertThat(passed).as("bearing %s", target).isTrue();
        }
        // Behind its left it never reaches
        assertThat(FerrymanPattern.between(-2.2, FerrymanPattern.DRAWN, FerrymanPattern.SWEPT)).isFalse();
    }

    @Test
    void withItsPatternGrownItSweepsBackAgain()
    {
        int second = Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS + FerrymanPattern.BETWEEN_TICKS;
        assertThat(FerrymanPattern.swingAt(second + 1, 2)).isEqualTo(1);
        assertThat(FerrymanPattern.swingBearing(second, 2)).isCloseTo(FerrymanPattern.SWEPT, within(1.0E-5F));
        assertThat(FerrymanPattern.swingBearing(second + FerrymanPattern.SWING_TICKS, 2)).isCloseTo(FerrymanPattern.DRAWN, within(1.0E-5F));
        assertThat(FerrymanPattern.swingAt(second - 1, 2)).as("not while it waits").isEqualTo(-1);
        assertThat(FerrymanPattern.sweepTicks(2)).isGreaterThan(second + FerrymanPattern.SWING_TICKS);
    }

    @Test
    void theOarIsDrawnWhereItStrikesAndMovesWithoutJumps()
    {
        for (int swings = 1; swings <= 2; swings++)
        {
            float[] pose = new float[2];
            FerrymanPattern.oarAt(0, swings, pose);
            assertThat(pose[0]).isEqualTo(FerrymanPattern.REST_BEARING);
            assertThat(pose[1]).isEqualTo(FerrymanPattern.REST_LEAN);
            float lastBearing = pose[0], lastLean = pose[1];
            for (float age = 0.25F; age <= FerrymanPattern.sweepTicks(swings); age += 0.25F)
            {
                FerrymanPattern.oarAt(age, swings, pose);
                assertThat(Math.abs(pose[0] - lastBearing)).as("bearing at %s with %d swings", age, swings).isLessThan(0.2F);
                assertThat(Math.abs(pose[1] - lastLean)).as("lean at %s with %d swings", age, swings).isLessThan(0.2F);
                lastBearing = pose[0];
                lastLean = pose[1];
                float struck = FerrymanPattern.swingBearing(age, swings);
                if (!Float.isNaN(struck))
                    assertThat(pose[0]).as("drawn where it strikes at %s", age).isCloseTo(struck, within(1.0E-5F));
            }
            assertThat(pose[0]).as("back at rest").isCloseTo(FerrymanPattern.REST_BEARING, within(1.0E-5F));
            assertThat(pose[1]).isCloseTo(FerrymanPattern.REST_LEAN, within(1.0E-5F));
        }
        // Low through the sweep, and well up over the figure at rest and drawn back
        float[] mid = FerrymanPattern.oarAt(Pilgrim.TELEGRAPH + FerrymanPattern.SWING_TICKS * 0.75F, 1, new float[2]);
        assertThat(mid[1]).as("leaning past level").isGreaterThan(Mth.HALF_PI);
        assertThat(FerrymanPattern.DRAWN_LEAN).isLessThan(Mth.HALF_PI);
    }

    @Test
    void aLaneRunsToTheWallAndHoldsWhoeverStandsInIt()
    {
        double[] box = { 0, 0, 23, 60 };
        assertThat(FerrymanPattern.laneLength(11.5, 10, 0, 1, box)).isCloseTo(50, within(1.0E-9));
        assertThat(FerrymanPattern.laneLength(11.5, 10, 1, 0, box)).isCloseTo(11.5, within(1.0E-9));
        double diagonal = Math.sqrt(0.5);
        assertThat(FerrymanPattern.laneLength(11.5, 10, diagonal, diagonal, box)).isCloseTo(11.5 / diagonal, within(1.0E-9));
        assertThat(FerrymanPattern.laneLength(-1, 10, 1, 0, box)).as("from outside").isZero();

        double[] at = FerrymanPattern.inLane(1, 8, 0, 1, new double[2]);
        assertThat(at[0]).isCloseTo(8, within(1.0E-9));
        assertThat(Math.abs(at[1])).isCloseTo(1, within(1.0E-9));
        double width = FerrymanPattern.lane(0);
        assertThat(FerrymanPattern.drawn(8, 1, 50, width)).isTrue();
        assertThat(FerrymanPattern.drawn(8, width / 2 + 0.1, 50, width)).as("beside it").isFalse();
        assertThat(FerrymanPattern.drawn(1, 0, 50, width)).as("at the Ferryman").isFalse();
        assertThat(FerrymanPattern.drawn(51, 0, 50, width)).as("past the wall").isFalse();
        assertThat(FerrymanPattern.lane(3)).isGreaterThan(width);
    }

    @Test
    void theTideRushesInFromTheFarEndRunsAndDrainsBack()
    {
        int flow = FerrymanPattern.flow(0);
        float[] covered = new float[2];
        FerrymanPattern.covered(FerrymanPattern.FUSE - 1, 40, flow, covered);
        assertThat(covered[1]).as("nothing through its fuse").isLessThanOrEqualTo(covered[0]);

        FerrymanPattern.covered(FerrymanPattern.FUSE + 4, 40, flow, covered);
        assertThat(covered[1]).isEqualTo(40);
        assertThat(covered[0]).as("rushing in from the far end").isCloseTo(40 - 4 * (float) FerrymanPattern.SURGE_SPEED, within(1.0E-4F));

        FerrymanPattern.covered(FerrymanPattern.FUSE + flow - 1, 40, flow, covered);
        assertThat(covered[0]).isZero();
        assertThat(covered[1]).as("all of it while it runs").isEqualTo(40);

        FerrymanPattern.covered(FerrymanPattern.FUSE + flow + FerrymanPattern.EBB / 2F, 40, flow, covered);
        assertThat(covered[0]).isZero();
        assertThat(covered[1]).as("draining from the far end").isCloseTo(20, within(1.0E-4F));

        FerrymanPattern.covered(FerrymanPattern.FUSE + flow + FerrymanPattern.EBB, 40, flow, covered);
        assertThat(covered[1]).as("gone once drained").isLessThanOrEqualTo(covered[0]);
        assertThat(FerrymanPattern.flow(3)).isGreaterThan(flow);
    }
}
