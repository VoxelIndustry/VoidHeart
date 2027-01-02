package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CrossingTest
{
    private static final Vec3     DOOR     = new Vec3(10, 65, 20.5);
    private static final Crossing CROSSING = new Crossing(BlockPos.ZERO, 0, DOOR, Direction.NORTH, List.of());

    @Test
    void doorstepLiesBeforeThePlane()
    {
        var step = CROSSING.doorstep(1);
        assertThat(step).isEqualTo(new Vec3(10, 65, 22.5));
        assertThat(CROSSING.before(step)).isEqualTo(2);
        assertThat(CROSSING.through(step)).isFalse();
        assertThat(CROSSING.through(DOOR)).isTrue();
        assertThat(CROSSING.through(new Vec3(13, 65, 12))).isTrue();
    }

    @Test
    void everybodyOfTheLargestSquadPassesOnTheWayLaid()
    {
        var from = CROSSING.doorstep(1.7);
        var trail = new Trail(List.of(new MarchWay.Point(from, true)), 0);
        trail.lead(CROSSING.on(from, true));
        while (trail.step(Trail.PACE) > 1e-6)
        {
        }
        for (int place = 0; place < MusterBalance.MOST; place++)
            for (boolean outward : new boolean[] { true, false })
                assertThat(CROSSING.through(trail.spot(MusterRanks.slot(place, MusterBalance.MOST, outward)).at())).as("place %d", place).isTrue();
    }

    @Test
    void climbsOntoARaisedSillBeforeThePlane()
    {
        var from = CROSSING.doorstep(0.6).subtract(0, 1, 0);
        for (var point : CROSSING.on(from, false))
        {
            assertThat(point.wide()).isFalse();
            if (CROSSING.before(point.at()) <= 1)
                assertThat(point.at().y).isCloseTo(65, within(1e-9));
        }
    }

    @Test
    void headGoesBackToTheDoorstep()
    {
        var from = CROSSING.doorstep(1);
        var trail = new Trail(List.of(new MarchWay.Point(from.add(0, 0, 3), true)), 0);
        trail.lead(List.of(new MarchWay.Point(from.add(0, 0, 3), true), new MarchWay.Point(from.add(0, 0, 2.5), true), new MarchWay.Point(from.add(0, 0, 2), true),
                new MarchWay.Point(from.add(0, 0, 1.5), true), new MarchWay.Point(from.add(0, 0, 1), true), new MarchWay.Point(from.add(0, 0, 0.5), true)));
        trail.append(CROSSING.on(from.add(0, 0, 0.5), true));
        for (int tick = 0; tick < 60; tick++)
            trail.step(Trail.PACE);
        double past = 2 - CROSSING.before(trail.head());
        assertThat(past).isPositive();
        assertThat(trail.back(past)).isCloseTo(past, within(1e-9));
        assertThat(CROSSING.before(trail.head())).isCloseTo(2, within(1e-6));
        assertThat(trail.left()).isLessThan(2 * MarchWay.STEP);
    }
}
