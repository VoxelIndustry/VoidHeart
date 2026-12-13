package net.voxelindustry.voidheart.common.invasion.cannon;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CannonAimTest
{
    @Test
    void itPointsAsMinecraftTurns()
    {
        assertThat(CannonAim.toward(0, 0, 10)[0]).isCloseTo(0, within(1e-4F));
        assertThat(CannonAim.toward(-10, 0, 0)[0]).isCloseTo(90, within(1e-4F));
        assertThat(CannonAim.toward(10, 0, 0)[0]).isCloseTo(-90, within(1e-4F));
        assertThat(CannonAim.toward(0, 10, 10)[1]).isCloseTo(45, within(1e-4F));
        assertThat(CannonAim.toward(0, 100, 0)[1]).isCloseTo(90, within(1e-4F));
        assertThat(CannonAim.toward(0, -10, 10)[1]).isZero();
    }

    @Test
    void itTurnsTheShortWayAtItsPace()
    {
        var turned = CannonAim.slew(170, 10, -170, 10, 5);
        assertThat(turned[0]).isCloseTo(175, within(1e-4F));
        turned = CannonAim.slew(175, 10, -170, 10, 10);
        assertThat(turned[0]).isCloseTo(-175, within(1e-4F));
        turned = CannonAim.slew(0, 0, 3, 60, 5);
        assertThat(turned[0]).isCloseTo(3, within(1e-4F));
        assertThat(turned[1]).isCloseTo(5, within(1e-4F));
    }

    @Test
    void itReachesItsTargetAndKnowsIt()
    {
        float yaw = 0, pitch = 0;
        var want = CannonAim.toward(-30, 80, -40);
        for (int tick = 0; tick < 200 && !CannonAim.onTarget(yaw, pitch, want[0], want[1], 1); tick++)
        {
            var turned = CannonAim.slew(yaw, pitch, want[0], want[1], CannonBalance.SLEW_PER_TICK);
            yaw = turned[0];
            pitch = turned[1];
        }
        assertThat(CannonAim.onTarget(yaw, pitch, want[0], want[1], 1)).isTrue();
        assertThat(CannonAim.onTarget(yaw + 10, pitch, want[0], want[1], 1)).isFalse();
    }

    @Test
    void anglesWrap()
    {
        assertThat(CannonAim.wrap(190)).isCloseTo(-170, within(1e-4F));
        assertThat(CannonAim.wrap(-190)).isCloseTo(170, within(1e-4F));
        assertThat(CannonAim.wrap(720)).isZero();
    }
}
