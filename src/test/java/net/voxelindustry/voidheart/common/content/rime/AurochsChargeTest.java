package net.voxelindustry.voidheart.common.content.rime;

import net.voxelindustry.voidheart.common.content.rime.AurochsCharge.Event;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge.Phase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AurochsChargeTest
{
    private static AurochsCharge running()
    {
        var charge = new AurochsCharge();
        assertThat(charge.paw(0)).isTrue();
        for (int tick = 1; tick < AurochsCharge.PAW_TICKS; tick++)
            assertThat(charge.tick(false, false)).isEqualTo(Event.NONE);
        assertThat(charge.tick(false, false)).isEqualTo(Event.RUN);
        return charge;
    }

    @Test
    void pawing_isTheTellBeforeTheRun()
    {
        var charge = new AurochsCharge();
        charge.paw(90);
        assertThat(charge.phase()).isEqualTo(Phase.PAW);
        assertThat(charge.isCharging()).isFalse();
        charge.aim(45);
        assertThat(charge.heading()).isEqualTo(45);
        for (int tick = 1; tick <= AurochsCharge.PAW_TICKS; tick++)
            charge.tick(false, false);
        assertThat(charge.phase()).isEqualTo(Phase.RUN);
        assertThat(charge.speed()).isEqualTo(AurochsCharge.RUN_SPEED);
        // Its heading is held once it runs
        charge.aim(0);
        assertThat(charge.heading()).isEqualTo(45);
    }

    @Test
    void aWallAtFullRun_stunsIt()
    {
        var charge = running();
        assertThat(charge.tick(true, false)).isEqualTo(Event.STUNNED);
        assertThat(charge.phase()).isEqualTo(Phase.STUN);
        for (int tick = 1; tick < AurochsCharge.STUN_TICKS; tick++)
            assertThat(charge.tick(false, false)).isEqualTo(Event.NONE);
        assertThat(charge.tick(false, false)).isEqualTo(Event.RECOVERED);
        assertThat(charge.phase()).isEqualTo(Phase.ROAM);
    }

    @Test
    void aSpentRun_brakesQuicklyOnStoneAndSlidesOnIce()
    {
        var stone = running();
        int stoneTicks = brakeOut(stone, false);
        var ice = running();
        int iceTicks = brakeOut(ice, true);
        assertThat(stoneTicks).isLessThanOrEqualTo(6);
        assertThat(iceTicks).isGreaterThan(stoneTicks * 8);
        assertThat(AurochsCharge.slide(AurochsCharge.RUN_SPEED, false)).isLessThan(1.5);
        assertThat(AurochsCharge.slide(AurochsCharge.RUN_SPEED, true)).isGreaterThan(12);
    }

    private static int brakeOut(AurochsCharge charge, boolean onIce)
    {
        for (int tick = 0; tick < AurochsCharge.RUN_TICKS; tick++)
            assertThat(charge.tick(false, onIce)).isEqualTo(Event.NONE);
        assertThat(charge.phase()).isEqualTo(Phase.BRAKE);
        for (int tick = 1; tick < 1000; tick++)
        {
            if (charge.tick(false, onIce) == Event.STOPPED)
                return tick;
        }
        throw new AssertionError("Never stopped");
    }

    @Test
    void aWallMetWhileSlow_stopsItWithoutAStun()
    {
        var charge = running();
        for (int tick = 0; tick < AurochsCharge.RUN_TICKS; tick++)
            charge.tick(false, true);
        while (charge.speed() >= AurochsCharge.STUN_SPEED)
            charge.tick(false, true);
        assertThat(charge.tick(true, true)).isEqualTo(Event.STOPPED);
        assertThat(charge.phase()).isEqualTo(Phase.ROAM);
    }

    @Test
    void afterACharge_itWaitsBeforeItPawsAgain()
    {
        var charge = running();
        charge.tick(true, false);
        for (int tick = 0; tick < AurochsCharge.STUN_TICKS; tick++)
            charge.tick(false, false);
        assertThat(charge.canCharge(10)).isFalse();
        assertThat(charge.paw(0)).isFalse();
        for (int tick = 0; tick < AurochsCharge.COOLDOWN_TICKS; tick++)
            charge.tick(false, false);
        assertThat(charge.canCharge(10)).isTrue();
        assertThat(charge.canCharge(AurochsCharge.MIN_DISTANCE - 1)).isFalse();
        assertThat(charge.canCharge(AurochsCharge.MAX_DISTANCE + 1)).isFalse();
    }

    @Test
    void breath_reachesTheFloorBeforeItNearestFirst()
    {
        // Yaw 0 faces south, +z
        var cells = AurochsCharge.breath(0);
        assertThat(cells).isNotEmpty();
        assertThat(cells).allSatisfy(cell -> assertThat(cell[1]).isPositive());
        assertThat(cells.getFirst()).containsExactly(0, 1);
        for (int i = 1; i < cells.size(); i++)
        {
            var a = cells.get(i - 1);
            var b = cells.get(i);
            assertThat(a[0] * a[0] + a[1] * a[1]).isLessThanOrEqualTo(b[0] * b[0] + b[1] * b[1]);
        }
        // Facing east, +x
        assertThat(AurochsCharge.breath(-90)).allSatisfy(cell -> assertThat(cell[0]).isPositive());
    }

    @Test
    void step_andYawToward_agree()
    {
        for (float yaw : new float[] { 0, 90, -90, 180, 37 })
        {
            var step = AurochsCharge.step(yaw);
            float back = AurochsCharge.yawToward(step[0], step[1]);
            assertThat(AurochsCharge.isWithin(back, step[0], step[1], 1)).isTrue();
            assertThat(AurochsCharge.isWithin(yaw, step[0], step[1], 1)).isTrue();
        }
    }
}
