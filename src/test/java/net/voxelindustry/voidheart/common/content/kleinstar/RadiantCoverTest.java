package net.voxelindustry.voidheart.common.content.kleinstar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RadiantCoverTest
{
    private static long[] lit(Direction... faces)
    {
        var untils = new long[Direction.values().length];
        for (var face : faces)
            untils[face.ordinal()] = 100;
        return untils;
    }

    /** A body as wide as a player's, its west side at that x. */
    private static AABB body(double west)
    {
        return new AABB(west, 0, 0.2, west + 0.6, 1.8, 0.8);
    }

    @Test
    void onlyALitFaceBurnsWhoeverIsBesideIt()
    {
        assertThat(RadiantCover.beside(body(1.2), BlockPos.ZERO, lit(Direction.EAST))).isTrue();
        assertThat(RadiantCover.beside(body(1.2), BlockPos.ZERO, lit(Direction.WEST))).isFalse();
        assertThat(RadiantCover.beside(body(-0.8), BlockPos.ZERO, lit(Direction.WEST))).isTrue();
        assertThat(RadiantCover.beside(body(2.1), BlockPos.ZERO, lit(Direction.values()))).isFalse();
        assertThat(RadiantCover.beside(body(1.2), BlockPos.ZERO, lit())).isFalse();
    }
}
