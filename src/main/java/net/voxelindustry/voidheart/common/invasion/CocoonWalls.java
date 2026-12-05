package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * Where a spreader's cocoon may hang: the side of a solid block near the gorger, a wall, a column or a rib, with open air in front of it, a block or
 * two off the ground.
 */
public final class CocoonWalls
{
    /**
     * @param at     where the cocoon stands, in the open air in front of the side
     * @param toward from the cocoon to the block it hangs from
     */
    public record Wall(Vec3 at, Direction toward)
    {
    }

    private CocoonWalls()
    {
    }

    public static @Nullable Wall find(ServerLevel level, BlockPos from, RandomSource random)
    {
        int reach = InvasionBalance.SPREADER_WALL_REACH;
        var found = new ArrayList<Wall>();
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++)
                for (int dy = 1; dy <= 3; dy++)
                {
                    cursor.setWithOffset(from, dx, dy, dz);
                    if (!level.getBlockState(cursor).isAir() || !level.getBlockState(cursor.above()).isAir())
                        continue;
                    for (var side : Direction.Plane.HORIZONTAL)
                    {
                        var wall = cursor.relative(side);
                        if (level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite()))
                            found.add(new Wall(new Vec3(cursor.getX() + 0.5, cursor.getY() + 0.1, cursor.getZ() + 0.5), side));
                    }
                }
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }
}
