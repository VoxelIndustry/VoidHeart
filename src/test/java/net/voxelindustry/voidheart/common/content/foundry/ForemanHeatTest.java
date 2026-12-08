package net.voxelindustry.voidheart.common.content.foundry;

import net.voxelindustry.voidheart.common.content.foundry.ForemanHeat.Stage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ForemanHeatTest
{
    @Test
    void stagesRiseWithHeat()
    {
        assertThat(ForemanHeat.stage(0)).isEqualTo(Stage.COLD);
        assertThat(ForemanHeat.stage(ForemanHeat.HOT_FROM - 0.01F)).isEqualTo(Stage.COLD);
        assertThat(ForemanHeat.stage(ForemanHeat.HOT_FROM)).isEqualTo(Stage.HOT);
        assertThat(ForemanHeat.stage(ForemanHeat.WHITE_FROM)).isEqualTo(Stage.WHITE);
        assertThat(ForemanHeat.stage(ForemanHeat.MAX)).isEqualTo(Stage.WHITE);
    }

    @Test
    void fiveLandedBlowsBringAVent()
    {
        float heat = 0;
        for (int blow = 0; blow < 4; blow++)
            heat = ForemanHeat.afterBlow(heat);
        assertThat(ForemanHeat.mustVent(heat)).isFalse();
        assertThat(ForemanHeat.mustVent(ForemanHeat.afterBlow(heat))).isTrue();
    }

    @Test
    void fightingAloneBringsAVentInUnderAMinute()
    {
        float heat = 0;
        int ticks = 0;
        while (!ForemanHeat.mustVent(heat) && ticks < 20 * 120)
        {
            heat = ForemanHeat.afterTick(heat, true, false);
            ticks++;
        }
        assertThat(ticks).isLessThanOrEqualTo(20 * 60);
    }

    @Test
    void heatHoldsWhileVentingAndCoolsOutOfAFight()
    {
        assertThat(ForemanHeat.afterTick(50, true, true)).isEqualTo(50);
        assertThat(ForemanHeat.afterTick(50, false, false)).isLessThan(50);
        assertThat(ForemanHeat.afterTick(0, false, false)).isZero();
        assertThat(ForemanHeat.afterTick(ForemanHeat.MAX, true, false)).isEqualTo(ForemanHeat.MAX);
    }

    @Test
    void swingsQuickenAndBurnAsItHeats()
    {
        assertThat(ForemanHeat.windupTicks(Stage.HOT)).isLessThan(ForemanHeat.windupTicks(Stage.COLD));
        assertThat(ForemanHeat.windupTicks(Stage.WHITE)).isLessThan(ForemanHeat.windupTicks(Stage.HOT));
        assertThat(ForemanHeat.restTicks(Stage.WHITE)).isLessThan(ForemanHeat.restTicks(Stage.COLD));
        assertThat(ForemanHeat.burnSeconds(Stage.COLD)).isZero();
        assertThat(ForemanHeat.burnSeconds(Stage.HOT)).isPositive();
    }

    @Test
    void platesOpenHoldAndShut()
    {
        assertThat(ForemanHeat.plateOpening(0)).isZero();
        assertThat(ForemanHeat.plateOpening(ForemanHeat.VENT_OPEN_TICKS / 2F)).isBetween(0.4F, 0.6F);
        assertThat(ForemanHeat.plateOpening(ForemanHeat.VENT_OPEN_TICKS)).isEqualTo(1);
        assertThat(ForemanHeat.plateOpening(ForemanHeat.VENT_OPEN_TICKS + ForemanHeat.VENT_HOLD_TICKS)).isEqualTo(1);
        assertThat(ForemanHeat.plateOpening(ForemanHeat.VENT_TICKS - 1)).isBetween(0F, 0.5F);
        assertThat(ForemanHeat.plateOpening(ForemanHeat.VENT_TICKS)).isZero();
    }

    @Test
    void lostPlatesLowerItsArmor()
    {
        assertThat(ForemanHeat.armor(ForemanHeat.PLATES)).isEqualTo(12);
        assertThat(ForemanHeat.armor(0)).isEqualTo(ForemanHeat.ARMOR_BARE);
        assertThat(ForemanHeat.armor(2)).isLessThan(ForemanHeat.armor(3));
    }

    @Test
    void frontIsTheWayItFaces()
    {
        // Facing south (yaw 0) is +z
        assertThat(ForemanHeat.isFront(0, 0, 2)).isTrue();
        assertThat(ForemanHeat.isFront(0, 0, -2)).isFalse();
        assertThat(ForemanHeat.isFront(0, 2, 0)).isFalse();
        // Facing west (yaw 90) is -x
        assertThat(ForemanHeat.isFront(90, -2, 0)).isTrue();
        assertThat(ForemanHeat.isFront(90, 2, 0)).isFalse();
    }

    @Test
    void steamLiesOffItsFlanksOnly()
    {
        // Facing south, its flanks lie along x
        assertThat(ForemanHeat.inSteam(0, 2, 0)).isTrue();
        assertThat(ForemanHeat.inSteam(0, -2, 0.5)).isTrue();
        assertThat(ForemanHeat.inSteam(0, 0, 2)).isFalse();
        assertThat(ForemanHeat.inSteam(0, 0, -2)).isFalse();
        assertThat(ForemanHeat.inSteam(0, 0.2, 0)).isFalse();
        assertThat(ForemanHeat.inSteam(0, 5, 0)).isFalse();
        // Pushed further out the side it stands on
        double[] out = ForemanHeat.flank(0, ForemanHeat.side(0, 2, 0));
        assertThat(out[0]).isPositive();
        out = ForemanHeat.flank(0, ForemanHeat.side(0, -2, 0));
        assertThat(out[0]).isNegative();
        // Facing west, its flanks lie along z
        assertThat(ForemanHeat.inSteam(90, 0, 2)).isTrue();
        assertThat(ForemanHeat.inSteam(90, 2, 0)).isFalse();
    }

    @Test
    void glowWarmsFromDimRedToWhite()
    {
        int cold = ForemanHeat.glow(0);
        int hot = ForemanHeat.glow(60);
        int white = ForemanHeat.glow(ForemanHeat.MAX);
        assertThat(cold >> 16 & 0xFF).isGreaterThan(cold & 0xFF);
        assertThat(brightness(cold)).isLessThan(brightness(hot));
        assertThat(brightness(hot)).isLessThan(brightness(white));
        assertThat(white & 0xFF).isGreaterThan(150);
    }

    private static int brightness(int color)
    {
        return (color >> 16 & 0xFF) + (color >> 8 & 0xFF) + (color & 0xFF);
    }
}
