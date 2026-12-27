package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** What a scorpion pays, which way it goes over a wall and how its body lies. */
class ScorpionMovesTest
{
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);

    @Test
    void lookingIntoAWallClimbsItAndAwayComesDown()
    {
        var up = ScorpionClimb.steer(SOUTH, SOUTH, 1, 0);
        assertThat(up.up()).isCloseTo(1, within(1e-6));
        assertThat(up.along()).isCloseTo(0, within(1e-6));
        assertThat(ScorpionClimb.steer(SOUTH.scale(-1), SOUTH, 1, 0).up()).isCloseTo(-1, within(1e-6));
        assertThat(ScorpionClimb.steer(SOUTH, SOUTH, -1, 0).up()).isCloseTo(-1, within(1e-6));
        assertThat(ScorpionClimb.steer(new Vec3(0, -0.94, 0.34), SOUTH, 1, 0).up()).isLessThan(-0.9);
    }

    @Test
    void lookingAlongAWallGoesAlongIt()
    {
        // Facing south, west is to the right
        var west = new Vec3(-1, 0, 0);
        assertThat(ScorpionClimb.along(SOUTH)).isEqualTo(west);
        var way = ScorpionClimb.steer(west, SOUTH, 1, 0);
        assertThat(way.along()).isCloseTo(1, within(1e-6));
        assertThat(way.up()).isCloseTo(0, within(1e-6));
    }

    @Test
    void leftIsLeftOfWhoeverFacesTheWall()
    {
        assertThat(ScorpionClimb.steer(SOUTH, SOUTH, 0, 1).along()).isCloseTo(-1, within(1e-6));
        var both = ScorpionClimb.steer(SOUTH, SOUTH, 1, 1);
        assertThat(Math.hypot(both.along(), both.up())).isCloseTo(1, within(1e-6));
        assertThat(ScorpionClimb.steer(SOUTH, SOUTH, 0, 0)).isEqualTo(ScorpionClimb.Way.NONE);
    }

    @Test
    void oneBlowThatCatchesEveryoneAboardIsPaidOnce()
    {
        var charge = new ScorpionCharge(CAPACITY);
        assertThat(charge.struck(100, 7, 20, false)).isEqualTo(20);
        assertThat(charge.struck(100, 7, 20, false)).isZero();
        assertThat(charge.struck(101, 7, 20, false)).isZero();
        assertThat(CAPACITY - charge.get()).isEqualTo(20 * BLOW_COST);
        assertThat(charge.struck(102, 7, 26, false)).isEqualTo(6);
        assertThat(charge.struck(102, 8, 20, false)).as("another foe's blow").isEqualTo(20);
        assertThat(charge.struck(100 + BLOW_GRACE, 7, 20, false)).as("once its grace is over").isEqualTo(20);
    }

    @Test
    void aBlowTurnedOnThePincersCostsNoMoreThanTurningItDoes()
    {
        var charge = new ScorpionCharge(CAPACITY);
        charge.struck(100, 7, 40, true);
        charge.struck(100, 7, 40, false);
        assertThat(CAPACITY - charge.get()).as("its riders caught by the same blow").isEqualTo(PARRY_COST);
        charge.struck(200, 7, 3, true);
        assertThat(CAPACITY - charge.get()).isEqualTo(PARRY_COST + 3 * BLOW_COST);
    }

    @Test
    void pincersTurnOnlyWhatComesFromAheadSoonAfterTheyRise()
    {
        assertThat(ScorpionPincers.turns(0, SOUTH, new Vec3(1, 2, 6))).isTrue();
        assertThat(ScorpionPincers.turns(PARRY_TICKS, SOUTH, SOUTH)).isTrue();
        assertThat(ScorpionPincers.turns(PARRY_TICKS + 1, SOUTH, SOUTH)).isFalse();
        assertThat(ScorpionPincers.turns(-1, SOUTH, SOUTH)).isFalse();
        assertThat(ScorpionPincers.turns(0, SOUTH, new Vec3(5, 0, 0.5))).isFalse();
        assertThat(ScorpionPincers.turns(0, SOUTH, SOUTH.scale(-3))).isFalse();
    }

    @Test
    void aPincerIsFurthestOutAsItSnaps()
    {
        assertThat(ScorpionPincers.thrust(0)).isZero();
        assertThat(ScorpionPincers.thrust(PINCER_LANDS)).isEqualTo(1);
        assertThat(ScorpionPincers.gape(PINCER_LANDS - 0.5F)).isPositive();
        assertThat(ScorpionPincers.gape(PINCER_LANDS + 0.5F)).isNegative();
        assertThat(ScorpionPincers.thrust(ScorpionPincers.STRIKE_TICKS)).isZero();
        assertThat(PINCER_EVERY).isGreaterThanOrEqualTo(ScorpionPincers.STRIKE_TICKS);
    }

    @Test
    void aSlowWalkIsPaidForTooAndNothingGoesUnderEmpty()
    {
        var charge = new ScorpionCharge(CAPACITY);
        for (int tick = 0; tick < 1000; tick++)
            charge.went(0.01, false);
        assertThat(CAPACITY - charge.get()).isBetween(10 * RUN_COST - 1, 10 * RUN_COST);
        charge.fell(FREE_FALL);
        assertThat(CAPACITY - charge.get()).isLessThanOrEqualTo(10 * RUN_COST + 1);
        charge.spend(3.0 * CAPACITY);
        assertThat(charge.empty()).isTrue();
        assertThat(charge.get()).isZero();
        // What it couldn't pay isn't taken out of its next filling
        charge.set(CAPACITY);
        charge.went(1, false);
        assertThat(CAPACITY - charge.get()).isBetween(RUN_COST, RUN_COST + 1);
    }

    private static ScorpionFrame settled(float yaw, Direction wall, Vec3 moved)
    {
        var frame = new ScorpionFrame();
        frame.tick(yaw, null, Vec3.ZERO, true, 0);
        for (int tick = 0; tick < 80; tick++)
            frame.tick(yaw, wall, moved, wall == null, 0);
        return frame;
    }

    private static void near(Vec3 is, Vec3 wanted)
    {
        assertThat(is.distanceTo(wanted)).as(is + " should be " + wanted).isLessThan(0.02);
    }

    @Test
    void onTheFloorItPointsWhereItsYawDoes()
    {
        var west = settled(90, null, Vec3.ZERO).stance(Vec3.ZERO);
        near(west.ahead(), new Vec3(-1, 0, 0));
        near(west.up(), new Vec3(0, 1, 0));
        near(west.right(), new Vec3(0, 0, -1));
        near(settled(0, null, Vec3.ZERO).seat(DRIVER_ALONG, DRIVER_UP), new Vec3(0, DRIVER_UP, DRIVER_ALONG));
    }

    @Test
    void onAWallItsBackIsToTheRoomAndItsHeadUp()
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var frame = settled(side.toYRot(), side, new Vec3(0, 0.2, 0));
            var stance = frame.stance(Vec3.ZERO);
            near(stance.up(), side.getUnitVec3().scale(-1));
            near(stance.ahead(), new Vec3(0, 1, 0));
            // Its feet stand on the face its box is against, and its driver sits out from it
            near(stance.at(), side.getUnitVec3().scale(WIDTH / 2).add(0, HEIGHT / 2, 0));
            near(frame.seat(DRIVER_ALONG, DRIVER_UP), side.getUnitVec3().scale(WIDTH / 2 - DRIVER_UP - SEATS_OUT).add(0, HEIGHT / 2 + DRIVER_ALONG, 0));
        }
    }

    @Test
    void goingAlongAWallItPointsThatWay()
    {
        var stance = settled(0, Direction.SOUTH, new Vec3(0.2, 0, 0)).stance(Vec3.ZERO);
        near(stance.ahead(), new Vec3(1, 0, 0));
        near(stance.up(), new Vec3(0, 0, -1));
    }

    @Test
    void roundAnInnerCornerAndStoppedThereItLiesSquareToTheNewWall()
    {
        for (int way : new int[] { 1, -1 })
        {
            var frame = settled(0, Direction.SOUTH, new Vec3(0.2 * way, 0, 0));
            var next = way > 0 ? Direction.EAST : Direction.WEST;
            for (int tick = 0; tick < 80; tick++)
            {
                frame.tick(0, next, Vec3.ZERO, false, 0);
                assertThat(frame.turn(1).lengthSquared()).isCloseTo(1, within(1E-3F));
            }
            near(frame.stance(Vec3.ZERO).up(), next.getUnitVec3().scale(-1));
            near(frame.stance(Vec3.ZERO).ahead(), new Vec3(0, 1, 0));
        }
    }

    @Test
    void aStepIsTakenUpGradually()
    {
        var frame = settled(0, null, Vec3.ZERO);
        frame.tick(0, null, new Vec3(0, 1, 0.3), true, 0);
        assertThat(frame.offset(1).y).isBetween(-0.9, -0.3);
        for (int tick = 0; tick < 20; tick++)
            frame.tick(0, null, Vec3.ZERO, true, 0);
        assertThat(frame.offset(1).y).isCloseTo(0, within(0.01));
    }

    @Test
    void itHaulsItselfToHaveWhatItHoldsBetweenItsPincers()
    {
        for (double far : new double[] { 1, 3, PINCER_AHEAD, 7 })
        {
            var at = new Vec3(3, 10, -4);
            var limb = at.add(new Vec3(0.6, 0, 0.8).scale(far)).add(0, 5, 0);
            for (int tick = 0; tick < 40; tick++)
            {
                var haul = ScorpionPincers.haul(at, limb);
                assertThat(haul.length()).isLessThanOrEqualTo(GRIP_HAUL + 1e-9);
                assertThat(haul.y).isZero();
                at = at.add(haul);
            }
            assertThat(limb.subtract(at).horizontalDistance()).as("from " + far).isCloseTo(PINCER_AHEAD, within(1e-6));
        }
        assertThat(ScorpionPincers.haul(Vec3.ZERO, new Vec3(0, 4, 0))).isEqualTo(Vec3.ZERO);
    }

    @Test
    void itsArmsReachUpOnlyAtWhatIsOverThem()
    {
        assertThat(ScorpionPincers.lift(0, 6)).isZero();
        assertThat(ScorpionPincers.lift(3.1, 6.9)).isBetween(0.4F, 0.8F);
    }
}
