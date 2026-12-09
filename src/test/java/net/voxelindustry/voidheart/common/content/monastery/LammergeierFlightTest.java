package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LammergeierFlightTest
{
    private static final Vec3 HOME = new Vec3(0, 80, 0);

    @Test
    void circle_onItsRadius_fliesAlongIt()
    {
        var way = LammergeierFlight.circle(new Vec3(LammergeierFlight.CIRCLE_RADIUS, 80, 0), HOME, LammergeierFlight.CIRCLE_RADIUS);
        assertThat(way.length()).isCloseTo(1, within(1.0E-6));
        // Counter-clockwise seen from above: east of home, it heads south (+z)
        assertThat(way.z).isCloseTo(1, within(1.0E-6));
        assertThat(way.x).isCloseTo(0, within(1.0E-6));
    }

    @Test
    void circle_offItsRadius_turnsBackOntoIt()
    {
        var far = LammergeierFlight.circle(new Vec3(30, 80, 0), HOME, LammergeierFlight.CIRCLE_RADIUS);
        assertThat(far.x).as("turning in from outside").isNegative();
        var near = LammergeierFlight.circle(new Vec3(2, 80, 0), HOME, LammergeierFlight.CIRCLE_RADIUS);
        assertThat(near.x).as("turning out from inside").isPositive();
    }

    @Test
    void circle_belowItsHeight_climbs_andAboveIt_sinks()
    {
        assertThat(LammergeierFlight.circle(new Vec3(9, 70, 0), HOME, 9).y).isPositive();
        assertThat(LammergeierFlight.circle(new Vec3(9, 90, 0), HOME, 9).y).isNegative();
    }

    @Test
    void circle_overItsHome_stillGoesSomewhere()
    {
        var way = LammergeierFlight.circle(HOME, HOME, 9);
        assertThat(way.length()).isCloseTo(1, within(1.0E-6));
    }

    @Test
    void diveStart_withAGust_isUpwindAndHigh()
    {
        var prey = new Vec3(10, 64, 10);
        // A gust blowing east: the dive starts west of the prey, whichever side the bird is on
        var start = LammergeierFlight.diveStart(prey, new Vec3(30, 80, 10), Direction.EAST);
        assertThat(start.x).isCloseTo(10 - LammergeierFlight.LINE_UP_BACK, within(1.0E-6));
        assertThat(start.z).isCloseTo(10, within(1.0E-6));
        assertThat(start.y).isCloseTo(64 + LammergeierFlight.LINE_UP_HEIGHT, within(1.0E-6));
    }

    @Test
    void diveStart_inTheCalm_isOnTheBirdsOwnSide()
    {
        var prey = new Vec3(0, 64, 0);
        var start = LammergeierFlight.diveStart(prey, new Vec3(0, 80, -20), null);
        assertThat(start.z).isCloseTo(-LammergeierFlight.LINE_UP_BACK, within(1.0E-6));
        assertThat(start.x).isCloseTo(0, within(1.0E-6));
        // Straight over its prey it still picks a side
        assertThat(LammergeierFlight.diveStart(prey, new Vec3(0, 80, 0), null).horizontalDistance()).isCloseTo(LammergeierFlight.LINE_UP_BACK, within(1.0E-6));
    }

    @Test
    void diveSpeed_isFasterInAGust()
    {
        assertThat(LammergeierFlight.diveSpeed(true)).isGreaterThan(LammergeierFlight.diveSpeed(false));
        assertThat(LammergeierFlight.diveSpeed(false)).isEqualTo(LammergeierFlight.DIVE_SPEED);
    }

    @Test
    void approach_isTheWayItTravelsAcross()
    {
        assertThat(LammergeierFlight.approach(new Vec3(0, 80, 0), new Vec3(9, 72, 0))).isEqualTo(Direction.EAST);
        assertThat(LammergeierFlight.approach(new Vec3(0, 80, 0), new Vec3(-1, 72, -9))).isEqualTo(Direction.NORTH);
        assertThat(LammergeierFlight.approach(new Vec3(0, 80, 0), new Vec3(0, 72, 0))).isEqualTo(Direction.NORTH);
    }

    @Test
    void exposed_inTheOpen_butNotUnderARoof_norInTheLeeOfAWall()
    {
        assertThat(LammergeierFlight.exposed((x, y, z) -> false, 0, 64, 0, Direction.EAST)).isTrue();
        // A roof three over the prey's feet
        assertThat(LammergeierFlight.exposed((x, y, z) -> x == 0 && z == 0 && y == 67, 0, 64, 0, Direction.EAST)).isFalse();
        // A wall two to the west, the side a dive travelling east comes from
        assertThat(LammergeierFlight.exposed((x, y, z) -> x == -2 && z == 0 && y >= 64 && y <= 66, 0, 64, 0, Direction.EAST)).isFalse();
        // The same wall does nothing against a dive from the other side
        assertThat(LammergeierFlight.exposed((x, y, z) -> x == -2 && z == 0 && y >= 64 && y <= 66, 0, 64, 0, Direction.WEST)).isTrue();
    }

    @Test
    void climb_staysInItsRange_andTakesEveryHeight()
    {
        var seen = new java.util.HashSet<Integer>();
        for (long seed = -50; seed < 50; seed++)
        {
            int climb = LammergeierFlight.climb(seed * 0x9E3779B97F4A7C15L);
            assertThat(climb).isBetween(LammergeierFlight.FEWEST_CLIMB, LammergeierFlight.MOST_CLIMB);
            seen.add(climb);
        }
        assertThat(seen).hasSize(LammergeierFlight.MOST_CLIMB - LammergeierFlight.FEWEST_CLIMB + 1);
    }

    @Test
    void dropPoint_isOverWhereItSeized_orOverTheVoid()
    {
        var seized = new Vec3(4, 64, 4);
        assertThat(LammergeierFlight.dropPoint(seized, null, 9)).isEqualTo(new Vec3(4, 73, 4));
        assertThat(LammergeierFlight.dropPoint(seized, new Vec3(16, 64, -2), 9)).isEqualTo(new Vec3(16, 73, -2));
    }

    @Test
    void fallDamage_fromItsClimb_hurtsWithoutKillingOutright()
    {
        assertThat(LammergeierFlight.fallDamage(3)).isZero();
        assertThat(LammergeierFlight.fallDamage(LammergeierFlight.FEWEST_CLIMB)).isEqualTo(5);
        assertThat(LammergeierFlight.fallDamage(LammergeierFlight.MOST_CLIMB) + LammergeierFlight.GRAB_DAMAGE).as("a full carry on an unarmoured player")
                .isLessThan(20);
    }
}
