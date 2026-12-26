package net.voxelindustry.voidheart.common.content.shroud;

import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InkTugTest
{
    private static final long SEED = 1234L;

    @Test
    void theInkPullsToTheNearestGatesAltar()
    {
        for (int at = -2; at <= 2; at++)
        {
            int x = at * 300 + 17;
            int z = at * -170 + 40;
            var toward = InkTug.toward(SEED, x, 20, z);
            assertThat(toward).isNotNull();

            double found = Math.sqrt(toward.distToCenterSqr(x + 0.5, 20.5, z + 0.5));
            var here = DistrictPos.at(x, z);
            for (int dz = -3; dz <= 3; dz++)
            {
                for (int dx = -3; dx <= 3; dx++)
                {
                    var gate = DistrictPlans.get(SEED, new DistrictPos(here.x() + dx, here.z() + dz)).shroudGate();
                    if (gate != null)
                        assertThat(found).isLessThanOrEqualTo(Math.sqrt(
                                new net.minecraft.core.BlockPos(gate.altarX(), gate.altarY(), gate.altarZ()).distToCenterSqr(x + 0.5, 20.5, z + 0.5)));
                }
            }
        }
    }
}
