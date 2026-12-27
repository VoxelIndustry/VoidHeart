package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** A scorpion's feet stand while it goes over them, whatever it walks on. */
class ScorpionGaitTest
{
    private static final Vec3 UP = new Vec3(0, 1, 0), SOUTH = new Vec3(0, 0, 1);
    private static final ScorpionGait.Footing FLOOR = (leg, place, stance) -> new Vec3(place.x, 0, place.z);

    private static ScorpionGait.Stance stance(Vec3 at, Vec3 ahead, Vec3 up)
    {
        return new ScorpionGait.Stance(at, ahead, up, ahead.cross(up));
    }

    /** Walks 200 ticks, checking every foot as it goes, and says how often each stood still. */
    private static int[] walk(Vec3 ahead, Vec3 up, double speed, ScorpionGait.Footing footing)
    {
        var gait = new ScorpionGait();
        int[] stood = new int[ScorpionGait.LEGS];
        for (int tick = 0; tick < 200; tick++)
        {
            var stance = stance(ahead.scale(tick * speed), ahead, up);
            gait.tick(stance, tick == 0 ? Vec3.ZERO : ahead.scale(speed), footing);
            int bearing = 0;
            for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
            {
                if (gait.bears(leg))
                    bearing++;
                if (gait.foot(leg, 0).distanceTo(gait.foot(leg, 1)) < 1e-6)
                    stood[leg]++;
                var foot = gait.foot(leg, 1);
                assertThat(foot.dot(up)).as("a foot under what it stands on").isGreaterThan(-1e-6);
                var hip = stance.place(HIP_ALONG[ScorpionGait.row(leg)], ScorpionGait.side(leg) * HIP_ASIDE, HIP_UP);
                assertThat(foot.distanceTo(hip)).as("leg " + leg + " at " + speed + " a tick").isLessThan(UPPER + LOWER + 0.35);
            }
            assertThat(bearing).as("feet standing").isGreaterThanOrEqualTo(4);
        }
        return stood;
    }

    @Test
    void feetStandWhileItWalksAndRuns()
    {
        for (double speed : new double[] { 0.1, 0.22, 0.5 })
            for (int stood : walk(SOUTH, UP, speed, FLOOR))
                assertThat(stood).as("at " + speed).isGreaterThan(50);
    }

    @Test
    void itWalksUpAWallAsOnAFloor()
    {
        // A wall to the south, its back to the north
        var away = SOUTH.scale(-1);
        for (int stood : walk(UP, away, CLIMB, (leg, place, stance) -> new Vec3(place.x, place.y, 0)))
            assertThat(stood).isGreaterThan(50);
    }

    @Test
    void feetHangWhereThereIsNothing()
    {
        var gait = new ScorpionGait();
        var stance = stance(Vec3.ZERO, SOUTH, UP);
        for (int tick = 0; tick < 20; tick++)
            gait.tick(stance, Vec3.ZERO, (leg, place, s) -> null);
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
        {
            assertThat(gait.bears(leg)).isFalse();
            assertThat(gait.foot(leg, 1).y).isLessThan(0);
        }
        for (int tick = 0; tick < 10; tick++)
            gait.tick(stance, Vec3.ZERO, FLOOR);
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
        {
            assertThat(gait.bears(leg)).isTrue();
            assertThat(gait.foot(leg, 1).y).isCloseTo(0, within(1e-6));
        }
    }

    @Test
    void movedFarItsFeetGoWithIt()
    {
        var gait = new ScorpionGait();
        gait.tick(stance(Vec3.ZERO, SOUTH, UP), Vec3.ZERO, FLOOR);
        var there = stance(new Vec3(300, 0, 40), SOUTH, UP);
        gait.tick(there, Vec3.ZERO, FLOOR);
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
            assertThat(gait.foot(leg, 0).distanceTo(ScorpionGait.rest(leg, there))).isLessThan(1e-6);
    }
}
