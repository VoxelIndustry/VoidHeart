package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;

/**
 * The world as a keeper's feet know it: what stands in the way of anything, salt barring where a foot may be set, and land not loaded barring everything.
 */
public final class KeeperGround implements HallGround
{
    // What is lower than this is stepped on rather than over
    private static final double SCRAP = 0.3;

    private final Level level;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    public KeeperGround(Level level)
    {
        this.level = level;
    }

    private double height(int x, int y, int z)
    {
        pos.set(x, y, z);
        if (!level.isLoaded(pos))
            return 1;
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    @Override
    public boolean solid(int x, int y, int z)
    {
        return height(x, y, z) > SCRAP;
    }

    @Override
    public double top(int x, int y, int z)
    {
        return y + height(x, y, z);
    }

    @Override
    public boolean barred(int x, int y, int z)
    {
        pos.set(x, y, z);
        return !level.isLoaded(pos) || SaltWard.isSalt(level, pos) || DisruptionFields.holds(level, net.minecraft.world.phys.Vec3.atCenterOf(pos));
    }
}
