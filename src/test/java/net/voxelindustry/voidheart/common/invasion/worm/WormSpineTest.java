package net.voxelindustry.voidheart.common.invasion.worm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WormSpineTest
{
    @Test
    void theBodyLiesWhereTheHeadWentOverAHump()
    {
        var spine = new WormSpine();
        spine.layStraight(0, 60, 0, -90);
        // East along the sea, then rising out of it, then on
        for (double x = 0.1; x <= 10; x += 0.1)
            spine.advance(x, 60, 0);
        for (double x = 10.1; x <= 14; x += 0.1)
            spine.advance(x, 60 + (x - 10), 0);

        double[] head = spine.at(0);
        assertThat(head[0]).isCloseTo(14, within(0.11));
        assertThat(head[1]).isCloseTo(64, within(0.11));
        // Rising toward the head: facing east, as Minecraft counts yaw -90, and looking up, a negative pitch
        assertThat(head[3]).isCloseTo(-90, within(1e-3));
        assertThat(head[4]).isCloseTo(-45, within(1.0));

        // Back along the level stretch, the body lies flat in the sea
        double[] flat = spine.at(4 * Math.sqrt(2) + 5);
        assertThat(flat[0]).isCloseTo(5, within(0.2));
        assertThat(flat[1]).isCloseTo(60, within(1e-6));
        assertThat(flat[4]).isCloseTo(0, within(1e-6));
    }

    @Test
    void laidStraightTheTailIsAWholeLengthBehind()
    {
        var spine = new WormSpine();
        spine.layStraight(0, 70, 0, 0);
        double[] tail = spine.at(WormSpine.backOf(JormungandrBalance.SEGMENTS - 1));
        // Facing south (yaw 0), so the tail lies north of the head
        assertThat(tail[2]).isCloseTo(-WormSpine.backOf(JormungandrBalance.SEGMENTS - 1), within(1e-6));
        assertThat(tail[3]).isCloseTo(0, within(1e-6));
    }

    @Test
    void itKeepsOnlyWhatTheBodyNeeds()
    {
        var spine = new WormSpine();
        spine.layStraight(0, 70, 0, 0);
        for (int i = 1; i <= 2000; i++)
            spine.advance(0, 70, i * 0.3);
        assertThat(spine.length()).isLessThan(JormungandrBalance.LENGTH + 6);
        assertThat(spine.points().size()).isLessThan(200);
    }

    @Test
    void theBodyTapersToItsTail()
    {
        assertThat(JormungandrBalance.girth(0)).isEqualTo(JormungandrBalance.BODY_GIRTH);
        assertThat(JormungandrBalance.girth(JormungandrBalance.SEGMENTS - 1)).isCloseTo(JormungandrBalance.TAIL_GIRTH, within(1e-5F));
        for (int i = 1; i < JormungandrBalance.SEGMENTS; i++)
            assertThat(JormungandrBalance.girth(i)).isLessThanOrEqualTo(JormungandrBalance.girth(i - 1));
    }
}
