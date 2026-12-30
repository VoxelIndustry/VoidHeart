package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TentacleSlumpTest
{
    private static final double WHOLE = 150;
    private static final double DOCK  = 18;
    private static final TentacleSlump.Ground FLAT = (x, z) -> 0;

    @Test
    void heldItHangsStraightToTheCrown()
    {
        var tip = TentacleSlump.at(0, WHOLE, DOCK, 77, 3, 0, FLAT);
        assertThat(Math.hypot(tip[0], tip[2])).isLessThan(1e-4);
        assertThat(tip[1]).isEqualTo(DOCK);
        assertThat(TentacleSlump.at(40, WHOLE, DOCK, 77, 3, 0, FLAT)[1]).isEqualTo(DOCK + 40);
    }

    @Test
    void looseItsRootStaysAndEveryValveComesDownWithinReach()
    {
        for (double time = 0; time < 6000; time += 50)
        {
            var root = TentacleSlump.at(WHOLE, WHOLE, DOCK, time, 3, 1, FLAT);
            assertThat(Math.hypot(root[0], root[2])).isLessThan(1e-4);
            assertThat(root[1]).isCloseTo(DOCK + WHOLE, within(1e-6));
            for (int valve = 0; valve < TentacleValves.HEIGHTS.length; valve++)
                assertThat(TentacleSlump.at(TentacleValves.height(valve, WHOLE), WHOLE, DOCK, time, 3, 1, FLAT)[1]).isBetween(TentacleSlump.LIFT, 6.5);
        }
    }

    @Test
    void looseCloseUnderTheTearItStillHangsFromItsRoot()
    {
        for (double whole = 5; whole <= 45; whole++)
        {
            var root = TentacleSlump.at(whole, whole, DOCK, 77, 3, 1, FLAT);
            assertThat(Math.hypot(root[0], root[2])).isLessThan(1e-4);
            assertThat(root[1]).isCloseTo(DOCK + whole, within(1e-6));
            assertThat(TentacleSlump.at(0, whole, DOCK, 77, 3, 1, FLAT)[1]).isEqualTo(TentacleSlump.LIFT);
        }
    }

    @Test
    void howeverShortEveryValveHangsOnItAndComesDown()
    {
        for (double whole = 1; whole <= 60; whole++)
            for (int valve = 0; valve < TentacleValves.HEIGHTS.length; valve++)
            {
                double height = TentacleValves.height(valve, whole);
                assertThat(height).isLessThan(whole);
                for (double time = 0; time < 2000; time += 250)
                    assertThat(TentacleSlump.at(height, whole, DOCK, time, 3, 1, FLAT)[1]).isBetween(TentacleSlump.LIFT, 6.5);
            }
        assertThat(TentacleValves.height(3, WHOLE)).isEqualTo(TentacleValves.HEIGHTS[3]);
    }

    @Test
    void itsValvesLieOnHillsCliffsAndHollows()
    {
        TentacleSlump.Tops hill = (x, z) -> Math.max(0, x), cliff = (x, z) -> x >= 9 ? 30 : 0, hollow = (x, z) -> Math.max(-20, -Math.max(0, Math.abs(z) - 4));
        for (var tops : new TentacleSlump.Tops[] { hill, cliff, hollow })
            for (double time = 0; time < 6000; time += 25)
                for (int valve = 0; valve < TentacleValves.HEIGHTS.length; valve++)
                {
                    var at = TentacleSlump.at(TentacleValves.height(valve, WHOLE), WHOLE, DOCK, time, 3, 1, TentacleSlump.over(tops));
                    int land = tops.at((int) Math.floor(at[0] + 0.5), (int) Math.floor(at[2] + 0.5));
                    assertThat(at[1]).isGreaterThanOrEqualTo(land + TentacleSlump.LIFT - 1e-6);
                    if (tops != cliff)
                        assertThat(at[1]).isLessThan(land + 14.5);
                }
    }

    @Test
    void theGroundItLiesOnMissesNoRidge()
    {
        for (int ridge = -9; ridge <= 9; ridge++)
        {
            int at = ridge;
            assertThat(TentacleSlump.over((x, z) -> x == at ? 10 : 0).height(at, 0)).isGreaterThanOrEqualTo(10 - 1e-9);
            assertThat(TentacleSlump.over((x, z) -> z == at ? 10 : 0).height(0, at)).isGreaterThanOrEqualTo(10 - 1e-9);
        }
    }

    @Test
    void theGroundItLiesOnHasNoStep()
    {
        var ground = TentacleSlump.over((x, z) -> x >= 9 ? 30 : 0);
        for (double x = -20; x < 30; x += 0.1)
            assertThat(Math.abs(ground.height(x + 0.1, 3) - ground.height(x, 3))).isLessThan(1);
    }

    @Test
    void looseItIsUnbrokenAndMovesWithoutAJump()
    {
        double widest = 0;
        var first = TentacleSlump.at(5, WHOLE, DOCK, 0, 3, 1, FLAT);
        for (double time = 0; time < 2000; time++)
        {
            var valve = TentacleSlump.at(5, WHOLE, DOCK, time, 3, 1, FLAT);
            assertThat(distance(valve, TentacleSlump.at(5, WHOLE, DOCK, time + 1, 3, 1, FLAT))).isLessThan(0.35);
            widest = Math.max(widest, distance(valve, first));
            if (time % 100 == 0)
                for (double up = 0; up < WHOLE; up++)
                    assertThat(distance(TentacleSlump.at(up, WHOLE, DOCK, time, 3, 1, FLAT), TentacleSlump.at(up + 1, WHOLE, DOCK, time, 3, 1, FLAT))).isLessThan(1.6);
        }
        assertThat(widest).isGreaterThan(8);
    }

    @Test
    void itLiesOnTheLand()
    {
        assertThat(TentacleSlump.at(5, WHOLE, DOCK, 10, 3, 1, (x, z) -> 4)[1]).isCloseTo(TentacleSlump.LIFT + 4, within(1e-6));
    }

    private static double distance(double[] a, double[] b)
    {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }
}
