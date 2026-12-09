package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PressCycleTest
{
    private static final int TRAVEL = 3;

    @Test
    void theHammerLandsOncePerBeat_onTheDie()
    {
        for (var pos : new BlockPos[] { new BlockPos(0, 64, 0), new BlockPos(17, 40, -230), new BlockPos(-5, 12, 99) })
        {
            long seed = PressCycle.seed(pos);
            int period = PressCycle.period(seed);
            int impacts = 0;
            for (long time = 1000; time < 1000 + period; time++)
            {
                if (!PressCycle.isImpact(seed, time))
                    continue;
                impacts++;
                assertThat(PressCycle.phase(seed, time)).isEqualTo(PressCycle.Phase.FALLING);
                assertThat(PressCycle.drop(seed, time, TRAVEL)).isCloseTo(TRAVEL, within(1.0E-9));
                assertThat(PressCycle.ticksUntilImpact(seed, time)).isZero();
                assertThat(PressCycle.ticksUntilImpact(seed, time - 5)).isEqualTo(5);
            }
            assertThat(impacts).as("impacts per beat at %s", pos).isEqualTo(1);
        }
    }

    @Test
    void theHammerRestsUp_warnsHigher_andStaysOnTheDieAfterLanding()
    {
        long seed = PressCycle.seed(new BlockPos(3, 70, 8));
        long time = 5000;
        while (PressCycle.phase(seed, time) != PressCycle.Phase.REST)
            time++;
        assertThat(PressCycle.drop(seed, time, TRAVEL)).isZero();

        while (PressCycle.phase(seed, time) != PressCycle.Phase.WARNING)
            time++;
        assertThat(PressCycle.drop(seed, time + PressCycle.WARNING_TICKS - 1, TRAVEL)).isNegative();

        while (!PressCycle.isImpact(seed, time))
            time++;
        for (int down = 1; down <= PressCycle.DOWN_TICKS; down++)
            assertThat(PressCycle.drop(seed, time + down, TRAVEL)).as("%d ticks after landing", down).isCloseTo(TRAVEL, within(1.0E-9));
        assertThat(PressCycle.drop(seed, time + 1 + PressCycle.DOWN_TICKS + PressCycle.LIFT_TICKS, TRAVEL)).isCloseTo(0, within(1.0E-9));
    }

    @Test
    void neighbouringPresses_keepTheirOwnClocks()
    {
        long a = PressCycle.seed(new BlockPos(10, 60, 10));
        long b = PressCycle.seed(new BlockPos(14, 60, 10));
        long firstA = 0, firstB = 0;
        while (!PressCycle.isImpact(a, firstA))
            firstA++;
        while (!PressCycle.isImpact(b, firstB))
            firstB++;
        assertThat(firstA == firstB && PressCycle.period(a) == PressCycle.period(b)).isFalse();
    }

    @Test
    void aBelt_easesAStandingCreatureAlong_andNeverBrakesAFasterOne()
    {
        var motion = Vec3.ZERO;
        for (int tick = 0; tick < 3; tick++)
            motion = ConveyorMotion.carried(motion, Direction.EAST);
        assertThat(motion.x).isPositive().isLessThanOrEqualTo(ConveyorMotion.SPEED);
        assertThat(motion.z).isZero();

        var running = new Vec3(0.5, 0, 0.2);
        assertThat(ConveyorMotion.carried(running, Direction.EAST)).isEqualTo(running);

        var against = ConveyorMotion.carried(new Vec3(0, 0, 0.1), Direction.NORTH);
        assertThat(against.z).isLessThan(0.1);
        assertThat(against.x).isZero();
    }
}
