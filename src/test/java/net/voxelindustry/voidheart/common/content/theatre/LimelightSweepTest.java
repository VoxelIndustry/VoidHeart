package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LimelightSweepTest
{
    @Test
    void beam_pitchesDownAlongTheWayTheLampFaces()
    {
        // Yaw 0 is south as Minecraft counts it
        var south = LimelightSweep.direction(0);
        assertThat(south.z).isPositive();
        assertThat(south.x).isCloseTo(0, within(1.0E-9));
        assertThat(south.y).isCloseTo(-Math.sin(Math.toRadians(LimelightSweep.PITCH_DEGREES)), within(1.0E-9));
        assertThat(south.length()).isCloseTo(1, within(1.0E-9));
        assertThat(LimelightSweep.direction(90).x).as("west").isNegative();
    }

    @Test
    void sweep_staysWithinItsSwingAndWidensWithDifficulty()
    {
        double phase = LimelightSweep.phase(42);
        for (int difficulty = 1; difficulty <= 5; difficulty++)
        {
            double swing = LimelightSweep.swingDegrees(difficulty);
            double widest = 0;
            for (int time = 0; time < LimelightSweep.PERIOD_TICKS; time++)
                widest = Math.max(widest, Math.abs(LimelightSweep.yaw(180, time, phase, difficulty) - 180));
            assertThat(widest).isLessThanOrEqualTo(swing + 1.0E-9).isGreaterThan(swing * 0.95);
            if (difficulty > 1)
                assertThat(swing).isGreaterThan(LimelightSweep.swingDegrees(difficulty - 1));
        }
    }

    @Test
    void neighbouringLamps_swingOutOfStep()
    {
        assertThat(LimelightSweep.phase(1)).isNotEqualTo(LimelightSweep.phase(2));
        assertThat(LimelightSweep.phase(1)).isBetween(0.0, Math.PI * 2);
    }

    @Test
    void beam_catchesWhatStandsInItsConeAndInRange()
    {
        var lens = new Vec3(0, 8, 0);
        var direction = LimelightSweep.direction(0);
        assertThat(LimelightSweep.inBeam(lens, direction, lens.add(direction.scale(10)))).isTrue();
        assertThat(LimelightSweep.inBeam(lens, direction, lens.add(direction.scale(LimelightSweep.RANGE + 1)))).as("out of range").isFalse();
        assertThat(LimelightSweep.inBeam(lens, direction, lens.add(direction.scale(10)).add(3, 0, 0))).as("beside the cone").isFalse();
        assertThat(LimelightSweep.inBeam(lens, direction, lens.subtract(direction.scale(5)))).as("behind the lamp").isFalse();
    }
}
