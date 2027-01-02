package net.voxelindustry.voidheart.client.render.conquest.last;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TableSinkTest
{
    private static final Vec3 EYE = new Vec3(3, 1.62, 4), TOP = new Vec3(1.5, 0.75, 1.5);

    @Test
    void goesFromTheEyeToJustOverTheMiddleLookingStraightDown()
    {
        assertThat(TableSink.at(EYE, TOP, 0)).isEqualTo(EYE);
        assertThat(TableSink.pitch(20, 0)).isEqualTo(20);
        var ends = TableSink.at(EYE, TOP, 1);
        assertThat(ends.distanceTo(TOP.add(0, TableSink.CLEAR, 0))).isLessThan(1e-6);
        assertThat(TableSink.pitch(20, 1)).isEqualTo(90);
    }

    @Test
    void neverGoesThroughTheTopNorJolts()
    {
        var was = EYE;
        double paceWas = 0;
        for (int step = 1; step <= 40; step++)
        {
            var at = TableSink.at(EYE, TOP, step / 40.0);
            double pace = at.distanceTo(was);
            assertThat(at.y).isGreaterThanOrEqualTo(TOP.y + TableSink.CLEAR - 1e-9);
            assertThat(Math.abs(pace - paceWas)).as("jolt at " + step).isLessThan(0.05);
            was = at;
            paceWas = pace;
        }
    }

    @Test
    void isOverTheMiddleBeforeItDrops()
    {
        var over = TableSink.at(EYE, TOP, 0.56);
        assertThat(Math.hypot(over.x - TOP.x, over.z - TOP.z)).isLessThan(0.01);
        assertThat(over.y).isGreaterThan(TOP.y + 0.9);
    }
}
