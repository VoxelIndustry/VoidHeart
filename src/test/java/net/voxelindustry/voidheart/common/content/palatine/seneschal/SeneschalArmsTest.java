package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.Act;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SeneschalArmsTest
{
    private static final double[][] AIMS = { { 0, 30, 0 }, { 40, 25, 0 }, { -44, 50, 0 }, { 10, 44, 24 } };

    private static double far(double[] a, double[] b)
    {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    /** No joint ever jumps, whatever it does, and what ends by itself starts and ends at rest. */
    @Test
    void movesWithoutJumping()
    {
        for (var act : Act.values())
        {
            for (int side : new int[] { 1, -1 })
            {
                for (double[] aim : AIMS)
                {
                    int ticks = act.ticks == 0 ? 60 : act.ticks;
                    var last = SeneschalArms.pose(act, side, aim, 0);
                    for (double t = 0.25; t <= ticks; t += 0.25)
                    {
                        var pose = SeneschalArms.pose(act, side, aim, t);
                        assertThat(far(last.wrist(), pose.wrist())).as("%s's wrist at %s", act, t).isLessThan(10);
                        assertThat(far(last.elbow(), pose.elbow())).as("%s's elbow at %s", act, t).isLessThan(10);
                        assertThat(pose.wrist()[2]).as("%s's height at %s", act, t).isGreaterThanOrEqualTo(SeneschalArms.FLAT - 1e-6);
                        last = pose;
                    }
                }
            }
        }
        var rest = SeneschalArms.pose(Act.REST, 1, AIMS[0], 0);
        for (var act : new Act[] { Act.SLAM, Act.SWEEP, Act.CLAP, Act.PLUCK })
        {
            assertThat(far(SeneschalArms.pose(act, 1, AIMS[1], 0).wrist(), rest.wrist())).as("%s begins", act).isLessThan(1e-3);
            assertThat(far(SeneschalArms.pose(act, 1, AIMS[1], act.ticks).wrist(), rest.wrist())).as("%s ends", act).isLessThan(1e-3);
        }
        assertThat(far(SeneschalArms.pose(Act.LAY, 1, AIMS[0], Act.LAY.ticks).wrist(), SeneschalArms.pose(Act.LAID, 1, AIMS[0], 0).wrist())).isLessThan(1e-6);
        assertThat(far(SeneschalArms.pose(Act.FOLD, 1, AIMS[0], Act.FOLD.ticks).wrist(), SeneschalArms.pose(Act.SHELF, 1, AIMS[0], 0).wrist())).isLessThan(1e-6);
    }

    /** A slam comes down where it was aimed, and a sweep passes every place along its band. */
    @Test
    void landsWhereItAims()
    {
        for (double[] aim : AIMS)
        {
            var down = SeneschalArms.pose(Act.SLAM, -1, aim, SeneschalArms.SLAM_RISE + SeneschalArms.SLAM_FALL);
            assertThat(far(down.wrist(), new double[] { aim[0], aim[1], aim[2] + SeneschalArms.FLAT })).isLessThan(1e-9);
        }
        var from = SeneschalArms.pose(Act.SWEEP, 1, AIMS[0], SeneschalArms.SWEEP_SET).wrist();
        var to = SeneschalArms.pose(Act.SWEEP, 1, AIMS[0], SeneschalArms.SWEEP_SET + SeneschalArms.SWEEP_DRAW).wrist();
        assertThat(from[0]).isCloseTo(SeneschalBalance.SWEEP_FAR, within(1e-9));
        assertThat(to[0]).isCloseTo(-SeneschalBalance.SWEEP_FAR, within(1e-9));
        // Slow enough that no gap is left between one tick's hand and the next
        for (int t = SeneschalArms.SWEEP_SET; t < SeneschalArms.SWEEP_SET + SeneschalArms.SWEEP_DRAW; t++)
        {
            double step = Math.abs(SeneschalArms.pose(Act.SWEEP, 1, AIMS[0], t + 1).wrist()[0] - SeneschalArms.pose(Act.SWEEP, 1, AIMS[0], t).wrist()[0]);
            assertThat(step).isLessThan(2 * SeneschalBalance.SWEEP_HALF);
        }
    }

    /** The stair its arm makes is climbed a block at a time from the floor to its chest, with every tread borne and nothing over it. */
    @Test
    void armIsAStair()
    {
        for (int side : new int[] { 1, -1 })
        {
            var cells = new HashMap<String, ArmRamp.Piece>();
            ArmRamp.cells(side, (u, c, y, piece) -> assertThat(cells.put(u + " " + c + " " + y, piece)).as("a block laid once").isNull());
            for (int c = ArmRamp.LANE; c < ArmRamp.LANE + ArmRamp.WIDE; c++)
            {
                int height = 0;
                for (int tread = ArmRamp.SHELF; tread >= 0; tread--)
                {
                    int u = ArmRamp.along(tread, side);
                    assertThat(cells.get(u + " " + c + " " + height)).as("tread %d", tread).isEqualTo(ArmRamp.Piece.TREAD);
                    for (int up = 1; up <= 3; up++)
                        assertThat(cells).as("over tread %d", tread).doesNotContainKey(u + " " + c + " " + (height + up));
                    assertThat(ArmRamp.top(u + 0.5, c + 0.5, side)).isEqualTo(height + 1);
                    height++;
                }
                // Onto the shelf, level with the uppermost tread
                int onto = ArmRamp.along(0, side) - side;
                assertThat(cells.get(onto + " " + c + " " + ArmRamp.SHELF)).isEqualTo(ArmRamp.Piece.STONE);
                assertThat(cells).doesNotContainKey(onto + " " + c + " " + (ArmRamp.SHELF + 1));
            }
            assertThat(ArmRamp.top(0, ArmRamp.SHELF_FROM + 0.5, side)).isEqualTo(ArmRamp.SHELF + 1);
            assertThat(ArmRamp.top(-side * 20, ArmRamp.LANE + 1, side)).isNaN();
        }
    }
}
