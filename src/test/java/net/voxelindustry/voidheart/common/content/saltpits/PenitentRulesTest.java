package net.voxelindustry.voidheart.common.content.saltpits;

import net.voxelindustry.voidheart.common.content.saltpits.PenitentRules.Hood;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PenitentRulesTest
{
    @Test
    void soakedHood_shrugsOffFire_untilABurnDriesIt()
    {
        assertThat(PenitentRules.resistsFire(Hood.SOAKED)).isTrue();
        var dried = PenitentRules.scorch(Hood.SOAKED);
        assertThat(dried).isEqualTo(Hood.DRY);
        assertThat(PenitentRules.resistsFire(dried)).isFalse();
        assertThat(PenitentRules.scorch(dried)).isEqualTo(Hood.DRY);
    }

    @Test
    void hook_reachesBeyondItsJab_andNoFurtherThanItsPole()
    {
        assertThat(PenitentRules.HOOK_MIN).isLessThanOrEqualTo(PenitentRules.JAB_REACH);
        assertThat(PenitentRules.canHook(PenitentRules.JAB_REACH + 0.1)).isTrue();
        assertThat(PenitentRules.canHook(PenitentRules.HOOK_REACH)).isTrue();
        assertThat(PenitentRules.canHook(PenitentRules.HOOK_REACH + 0.1)).isFalse();
        assertThat(PenitentRules.canHook(1)).isFalse();
        assertThat(PenitentRules.HOOK_WINDUP).isLessThan(PenitentRules.HOOK_TICKS);
    }

    @Test
    void pull_pointsAtThePenitent_andCarriesToJustBeforeIt()
    {
        var speed = PenitentRules.pull(3, 0, 4);
        assertThat(speed[1]).isEqualTo(PenitentRules.HOOK_LIFT);
        double horizontal = Math.hypot(speed[0], speed[2]);
        assertThat(speed[0] / horizontal).isCloseTo(0.6, within(1e-9));
        assertThat(speed[2] / horizontal).isCloseTo(0.8, within(1e-9));
        assertThat(horizontal * PenitentRules.AIR_CARRY).isCloseTo(5 - PenitentRules.HOOK_LAND, within(1e-9));
    }

    @Test
    void pull_isHarderFromFurther_andNothingButALiftOnceClose()
    {
        double near = Math.hypot(PenitentRules.pull(3, 0, 0)[0], PenitentRules.pull(3, 0, 0)[2]);
        double far = Math.hypot(PenitentRules.pull(4.5, 0, 0)[0], PenitentRules.pull(4.5, 0, 0)[2]);
        assertThat(far).isGreaterThan(near);
        var close = PenitentRules.pull(1, 0, 0);
        assertThat(close[0]).isZero();
        assertThat(close[2]).isZero();
        assertThat(PenitentRules.pull(100, 0, 0)[0]).isEqualTo(PenitentRules.HOOK_MOST);
    }

    @Test
    void holdAt_isTheFloorCellNearestItsFoe()
    {
        var floor = List.of(new int[] { 0, 5, 0 }, new int[] { 3, 5, 0 }, new int[] { 3, 5, 3 });
        assertThat(PenitentRules.holdAt(floor, 10.5, 0.5)).isEqualTo(1);
        assertThat(PenitentRules.holdAt(floor, 4, 9)).isEqualTo(2);
        assertThat(PenitentRules.holdAt(floor, -6, 0)).isZero();
        assertThat(PenitentRules.holdAt(List.of(), 0, 0)).isEqualTo(-1);
    }

    @Test
    void lamp_turnsBlue_asNearAsThePitsLampsDo()
    {
        assertThat(PenitentRules.nearGas(0)).isTrue();
        assertThat(PenitentRules.nearGas(FiredampTile.LAMP_REACH)).isTrue();
        assertThat(PenitentRules.nearGas(FiredampTile.LAMP_REACH + 0.5)).isFalse();
    }
}
