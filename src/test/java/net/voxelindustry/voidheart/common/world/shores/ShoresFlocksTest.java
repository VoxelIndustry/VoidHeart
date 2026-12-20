package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;
import static org.assertj.core.api.Assertions.assertThat;

class ShoresFlocksTest
{
    private static final long[] SEEDS = { 1, 42, 1234567, -987654321L };
    /** The fewest perches a dominion offers, so a startled flock always has somewhere else to go. */
    private static final int    LEAST_PERCHES = 6;
    /** The farthest a bird may move in one tick, in blocks, so no phase of its flight jumps. */
    private static final double MOST_STEP     = 1.2;

    @Test
    void everyDominionOffersPerchesOnOpenEvenLandOverTheTide()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                String at = "seed " + seed + " dominion " + dominion;
                var flocks = plan.flocks(dominion);
                assertThat(flocks.perches()).as(at).hasSizeGreaterThanOrEqualTo(LEAST_PERCHES);
                int west = VoidShores.dominionWest(dominion);
                for (var perch : flocks.perches())
                {
                    assertThat(perch.x()).as(at).isBetween(west + ShoresFlocks.EDGE, west + VoidShores.DOMINION_WIDTH - ShoresFlocks.EDGE);
                    assertThat(-perch.z()).as(at + ": over the tide's reach").isGreaterThanOrEqualTo(ShoresTerrain.TIDE + ShoresFlocks.OVER_TIDE);
                    assertThat(-perch.z()).as(at + ": on the strand").isLessThan(ShoresTerrain.STRAND);
                    int ground = ShoresTerrain.surface(plan, perch.x(), perch.z());
                    assertThat(ground).as(at).isNotEqualTo(NONE);
                    // Feet on the land, or on a wreck's ring beside it, with nothing of another work over it
                    assertThat(perch.y()).as(at + ": the perch at %d %d", perch.x(), perch.z()).isBetween(ground, ground + 2);
                    for (var structure : plan.structures(dominion))
                    {
                        if (structure == plan.wrecks(dominion))
                            continue;
                        assertThat(structure.builtSpan(perch.x(), perch.z())).as(at + ": %s over the perch", structure.getClass().getSimpleName()).isNull();
                    }
                }
            }
        }
    }

    @Test
    void flocksStartOnPerchesFarApartWithTheirBirds()
    {
        for (long seed : SEEDS)
        {
            var plan = ShoresPlan.of(seed);
            for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            {
                var flocks = plan.flocks(dominion);
                assertThat(flocks.flocks()).hasSizeBetween(2, ShoresFlocks.FLOCKS);
                for (var flock : flocks.flocks())
                {
                    assertThat(flock.birds()).isBetween(ShoresFlocks.BIRDS_LEAST, ShoresFlocks.BIRDS_MOST);
                    var perch = flocks.perches().get(flock.perch());
                    for (var other : flocks.flocks())
                    {
                        if (other == flock)
                            continue;
                        var there = flocks.perches().get(other.perch());
                        assertThat(Math.hypot(there.x() - perch.x(), there.z() - perch.z())).isGreaterThanOrEqualTo(ShoresFlocks.START_APART);
                    }
                }
            }
        }
    }

    @Test
    void flocksAreLaidTheSameEveryTime()
    {
        var one = ShoresPlan.of(42).flocks(3);
        ShoresPlan.clear();
        var other = ShoresPlan.of(42).flocks(3);
        assertThat(other.perches()).isEqualTo(one.perches());
        assertThat(other.flocks()).isEqualTo(one.flocks());
    }

    @Test
    void restingBirdsPickOverTheGroundRoundTheirPerch()
    {
        var flight = GullFlight.Flight.resting(77, 12, 100, 65, -45, 0);
        IntBinaryOperator ground = (x, z) -> 65;
        boolean pecked = false, hopped = false;
        for (int bird = 0; bird < flight.birds(); bird++)
        {
            for (int tick = 0; tick < 1200; tick++)
            {
                var pose = GullFlight.at(flight, bird, tick, ground);
                assertThat(Math.hypot(pose.x() - 100.5, pose.z() + 44.5)).isLessThanOrEqualTo(GullFlight.REST + 0.01);
                assertThat(pose.y()).isBetween(65.0, 65 + GullFlight.HOP_HIGH + 0.01);
                pecked |= pose.peck() > 0.5F;
                hopped |= !pose.grounded();
            }
        }
        assertThat(pecked).as("some bird pecks").isTrue();
        assertThat(hopped).as("some bird hops").isTrue();
    }

    @Test
    void aStartledFlockRisesWheelsAndSettlesOnTheNextPerchWithoutAJump()
    {
        IntBinaryOperator ground = (x, z) -> x > 150 ? 67 : 65;
        var resting = GullFlight.Flight.resting(91, 10, 100, 65, -45, -500);
        long rose = 1000;
        var flight = resting.rise(rose, 180, 67, -50);
        assertThat(flight.resting(rose - 1)).isTrue();
        assertThat(flight.resting(rose)).isFalse();
        long landed = flight.landed();
        assertThat(landed).isEqualTo(rose + GullFlight.RISE + GullFlight.WHEEL + flight.travel());
        assertThat(flight.resting(landed)).isTrue();
        for (int bird = 0; bird < flight.birds(); bird++)
        {
            var last = GullFlight.at(flight, bird, rose - 1, ground);
            for (long tick = rose; tick <= landed + 20; tick++)
            {
                var pose = GullFlight.at(flight, bird, tick, ground);
                double step = Math.sqrt(Math.pow(pose.x() - last.x(), 2) + Math.pow(pose.y() - last.y(), 2) + Math.pow(pose.z() - last.z(), 2));
                assertThat(step).as("bird %d at %d", bird, tick).isLessThanOrEqualTo(MOST_STEP);
                long age = tick - rose;
                if (age >= GullFlight.RISE && age < GullFlight.RISE + GullFlight.WHEEL)
                {
                    assertThat(pose.y()).as("wheeling high").isGreaterThan(65 + GullFlight.HEIGHT - 4);
                    assertThat(Math.hypot(pose.x() - 100.5, pose.z() + 44.5)).as("over its perch").isLessThanOrEqualTo(11);
                }
                last = pose;
            }
            var down = GullFlight.at(flight, bird, landed + 1, ground);
            assertThat(Math.hypot(down.x() - 180.5, down.z() + 49.5)).as("on its new perch").isLessThanOrEqualTo(GullFlight.REST + 0.01);
            assertThat(down.y()).isBetween(67.0, 67 + GullFlight.HOP_HIGH + 0.01);
        }
    }

    @Test
    void aFlockWithNowhereElseToGoComesBackDownWhereItRose()
    {
        IntBinaryOperator ground = (x, z) -> 65;
        var flight = GullFlight.Flight.resting(5, 8, 10, 65, -45, 0).rise(200, 10, 65, -45);
        assertThat(flight.travel()).isEqualTo(GullFlight.GATHER + GullFlight.LAND);
        var down = GullFlight.at(flight, 0, flight.landed() + 1, ground);
        assertThat(Math.hypot(down.x() - 10.5, down.z() + 44.5)).isLessThanOrEqualTo(GullFlight.REST + 0.01);
    }
}
