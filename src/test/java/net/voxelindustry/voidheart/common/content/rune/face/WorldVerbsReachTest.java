package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WorldVerbsReachTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void burstItemReach_neverReachesBehindTheFace()
    {
        int r = RuneBalance.TARGET_ITEM_BURST_BLOCKS;
        for (var facing : Direction.values())
        {
            var rune = new BlockPos(0, 0, 0);
            var front = new AABB(rune.relative(facing));
            var reach = WorldVerbs.burstItemReach(front, facing);

            assertThat(reach.contains(Vec3.atCenterOf(rune))).as("%s: the rune's own block", facing).isFalse();
            assertThat(reach.contains(Vec3.atCenterOf(rune.relative(facing.getOpposite())))).as("%s: behind the rune", facing).isFalse();
            assertThat(reach.contains(front.getCenter())).as("%s: the block in front", facing).isTrue();
            var out = front.getCenter().add(facing.getStepX() * r, facing.getStepY() * r, facing.getStepZ() * r);
            assertThat(reach.contains(out)).as("%s: as far out as a burst gathers", facing).isTrue();
        }
    }

    @Test
    void burstItemReach_widensAcrossTheFace()
    {
        int r = RuneBalance.TARGET_ITEM_BURST_BLOCKS;
        var front = new AABB(new BlockPos(0, 1, 0));
        var reach = WorldVerbs.burstItemReach(front, Direction.UP);

        assertThat(reach.minX).isEqualTo(-r);
        assertThat(reach.maxX).isEqualTo(1 + r);
        assertThat(reach.minZ).isEqualTo(-r);
        assertThat(reach.maxZ).isEqualTo(1 + r);
        assertThat(reach.minY).isEqualTo(1);
        assertThat(reach.maxY).isEqualTo(2 + r);
    }
}
