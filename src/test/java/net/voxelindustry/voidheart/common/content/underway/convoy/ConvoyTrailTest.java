package net.voxelindustry.voidheart.common.content.underway.convoy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ConvoyTrailTest
{
    @Test
    void carsFollowWhereTheHeadWentRoundABend()
    {
        var trail = new ConvoyTrail();
        trail.lay(List.of(new double[] { 0, 0 }));
        for (double x = 0.1; x <= 10; x += 0.1)
            trail.advance(x, 0);
        for (double z = 0.1; z <= 10; z += 0.1)
            trail.advance(10, z);

        double[] head = trail.at(0, 0);
        assertThat(head[0]).isCloseTo(10, within(1e-6));
        assertThat(head[1]).isCloseTo(10, within(0.11));
        double[] car = trail.at(15, 0);
        assertThat(car[0]).isCloseTo(5, within(0.2));
        assertThat(car[1]).isCloseTo(0, within(1e-6));
        // Facing east along the leg it lies on, as Minecraft counts yaw: -90
        assertThat(car[2]).isCloseTo(-90, within(1e-3));
    }

    @Test
    void pastItsOldestPointTheWayRunsStraightOn()
    {
        var trail = new ConvoyTrail();
        trail.lay(List.of(new double[] { 5, 0 }, new double[] { 4, 0 }));
        double[] far = trail.at(10, 0);
        assertThat(far[0]).isCloseTo(-5, within(1e-6));
        assertThat(far[1]).isCloseTo(0, within(1e-6));
    }

    @Test
    void keepsNoMoreWayThanItsBodyNeeds()
    {
        var trail = new ConvoyTrail();
        trail.lay(List.of(new double[] { 0, 0 }));
        for (double x = 0.5; x <= 500; x += 0.5)
            trail.advance(x, 0);
        // The oldest kept point lies a little past the tail, and on from there the way only runs straight
        double[] tail = trail.at(ConvoyBalance.BODY_LENGTH, 0);
        assertThat(tail[0]).isCloseTo(500 - ConvoyBalance.BODY_LENGTH, within(1e-6));
    }
}
