package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class CartRunTest
{
    @Test
    void cart_gathersSpeedUpToAboutTwelveBlocksASecond()
    {
        double speed = 0;
        int ticks = 0;
        while (speed < CartRun.MAX_SPEED && ticks < CartRun.MAX_TICKS)
        {
            speed = CartRun.nextSpeed(speed, false);
            ticks++;
        }
        assertThat(speed * 20).isEqualTo(12, offset(0.01));
        assertThat(ticks).as("ticks to full speed on the flat").isLessThan(40);
        assertThat(CartRun.nextSpeed(CartRun.MAX_SPEED, true)).isEqualTo(CartRun.MAX_SPEED);
    }

    @Test
    void slope_speedsItFasterThanTheFlat()
    {
        assertThat(CartRun.nextSpeed(0.1, true)).isGreaterThan(CartRun.nextSpeed(0.1, false));
        assertThat(CartRun.nextSpeed(0, false)).isGreaterThan(0);
    }

    @Test
    void slopeHeight_runsFromItsLowEdgeToTheEdgeItRisesToward()
    {
        assertThat(CartRun.slopeHeight(4.0, 7.5, 4, 7, Direction.EAST)).isEqualTo(0, offset(1e-9));
        assertThat(CartRun.slopeHeight(4.75, 7.5, 4, 7, Direction.EAST)).isEqualTo(0.75, offset(1e-9));
        assertThat(CartRun.slopeHeight(4.75, 7.5, 4, 7, Direction.WEST)).isEqualTo(0.25, offset(1e-9));
        assertThat(CartRun.slopeHeight(4.5, 7.2, 4, 7, Direction.SOUTH)).isEqualTo(0.2, offset(1e-9));
        assertThat(CartRun.slopeHeight(4.5, 7.2, 4, 7, Direction.NORTH)).isEqualTo(0.8, offset(1e-9));
        assertThat(CartRun.slopeHeight(6, 7.5, 4, 7, Direction.EAST)).isEqualTo(1);
    }
}
