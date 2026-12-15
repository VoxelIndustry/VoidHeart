package net.voxelindustry.voidheart.common.content.shatterforge;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ForgeOverclockTest
{
    @Test
    void tickDraw_givenUnpoweredRecipeAtOwnPace_thenDrawsNothing()
    {
        assertThat(ForgeOverclock.tickDraw(0, 0)).isZero();
    }

    @Test
    void tickDraw_givenEachStep_thenEnergyPerCraftDoubles()
    {
        for (var power : new long[]{0, ForgeOverclock.POWERED_DRAW})
        {
            var base = power > 0 ? power : ForgeOverclock.BASE_DRAW;
            for (var step = 1; step <= ForgeOverclock.MAX_STEP; step++)
            {
                // A craft lasts 1/speed as many ticks, so what it costs is the tick draw over the speed
                var perCraft = ForgeOverclock.tickDraw(power, step) / ForgeOverclock.speed(step);
                assertThat(perCraft).isEqualTo(base * Math.pow(2, step));
            }
        }
    }

    @Test
    void tickDraw_givenPoweredRecipeAtOwnPace_thenDrawsItsPower()
    {
        assertThat(ForgeOverclock.tickDraw(ForgeOverclock.POWERED_DRAW, 0)).isEqualTo(ForgeOverclock.POWERED_DRAW);
    }

    @Test
    void percent_givenEachStep_thenFiftyHundredTwoHundred()
    {
        assertThat(ForgeOverclock.percent(0)).isZero();
        assertThat(ForgeOverclock.percent(1)).isEqualTo(50);
        assertThat(ForgeOverclock.percent(2)).isEqualTo(100);
        assertThat(ForgeOverclock.percent(3)).isEqualTo(200);
    }

    @Test
    void next_givenLastStep_thenWrapsToOff()
    {
        assertThat(ForgeOverclock.next(0, 2)).isEqualTo(1);
        assertThat(ForgeOverclock.next(2, 2)).isZero();
        assertThat(ForgeOverclock.next(3, 3)).isZero();
        assertThat(ForgeOverclock.next(0, 0)).isZero();
    }

    @Test
    void pace_givenHalfAgain_thenThreeTicksEveryTwo()
    {
        var pace = new ForgeOverclock.Pace();
        var total = 0;
        for (var i = 0; i < 20; i++)
            total += pace.advance(1.5);
        assertThat(total).isEqualTo(30);
        assertThat(pace.carried()).isZero();
    }

    @Test
    void pace_givenOwnPace_thenOneTickEachTick()
    {
        var pace = new ForgeOverclock.Pace();
        for (var i = 0; i < 5; i++)
            assertThat(pace.advance(1)).isEqualTo(1);
    }
}
