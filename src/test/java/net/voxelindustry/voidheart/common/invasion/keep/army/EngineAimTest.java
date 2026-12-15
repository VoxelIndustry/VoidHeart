package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EngineAimTest
{
    private static final Vec3 TOWER = new Vec3(0, 20, 0);

    @Test
    void bearsOnlyWithinReachAndItsTilt()
    {
        double range = KeepBalance.BALLISTA_RANGE;
        assertThat(EngineAim.bears(TOWER, new Vec3(30, 0, 0), range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).isTrue();
        assertThat(EngineAim.bears(TOWER, new Vec3(60, 20, 0), range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).as("past its reach").isFalse();
        // Straight down its own tower's foot is steeper than it tilts
        assertThat(EngineAim.bears(TOWER, new Vec3(1, 0, 0), range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).isFalse();
        // A flyer high over it is out of its arc, one off to the side in it
        assertThat(EngineAim.bears(TOWER, new Vec3(2, 40, 0), range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).isFalse();
        assertThat(EngineAim.bears(TOWER, new Vec3(30, 35, 0), range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).isTrue();
        assertThat(EngineAim.bears(TOWER, TOWER, range, KeepBalance.BALLISTA_DOWN, KeepBalance.BALLISTA_UP)).isFalse();
    }

    @Test
    void theTurretReachesTheCourtyardFromTheKeepsRoof()
    {
        // The keep's roof stands about 35 over the courtyard, and the keep itself takes the first 7 out
        var roof = new Vec3(0, 35, 0);
        for (double out : new double[] { 10, 16, 24, 40 })
            assertThat(EngineAim.bears(roof, new Vec3(out, 0, 0), KeepBalance.TURRET_RANGE, KeepBalance.TURRET_DOWN, KeepBalance.TURRET_UP)).as("%s out", out).isTrue();
    }

    @Test
    void theLineFollowsThenHoldsThenLooses()
    {
        int follows = 0;
        int locked = 0;
        int looses = 0;
        for (int laying = 1; laying <= KeepBalance.BALLISTA_LAY + 1; laying++)
        {
            if (EngineAim.follows(laying))
                follows++;
            if (EngineAim.locked(laying))
                locked++;
            if (EngineAim.looses(laying))
                looses++;
            assertThat(EngineAim.follows(laying) && EngineAim.locked(laying)).isFalse();
        }
        assertThat(follows).isEqualTo(KeepBalance.BALLISTA_LAY - KeepBalance.BALLISTA_LOCK);
        assertThat(locked).isEqualTo(KeepBalance.BALLISTA_LOCK);
        assertThat(looses).isOne();
        // Held still long enough for a player who sees it to step aside at a walk
        assertThat(KeepBalance.BALLISTA_LOCK).isGreaterThanOrEqualTo(6);
    }

    @Test
    void turnsTheShortWayByItsStep()
    {
        assertThat(EngineAim.turn(170, -170, 9)).isEqualTo(179);
        assertThat(EngineAim.turn(-170, 170, 9)).isEqualTo(-179);
        assertThat(EngineAim.turn(0, 5, 9)).isEqualTo(5);
        assertThat(EngineAim.turn(0, 90, 9)).isEqualTo(9);
        assertThat(EngineAim.turn(0, -90, 9)).isEqualTo(-9);
    }

    @Test
    void facesAlongAHeadingAsMinecraftCountsIt()
    {
        // Yaw 0 faces south, +z; 90 faces west, -x
        assertThat(EngineAim.yaw(new Vec3(0, 0, 1))).isCloseTo(0, within(1e-4F));
        assertThat(EngineAim.yaw(new Vec3(-1, 0, 0))).isCloseTo(0 + 90, within(1e-4F));
        assertThat(EngineAim.pitch(new Vec3(1, 1, 0))).isCloseTo(-45, within(1e-4F));
        assertThat(EngineAim.pitch(new Vec3(1, -1, 0))).isCloseTo(45, within(1e-4F));
    }
}
