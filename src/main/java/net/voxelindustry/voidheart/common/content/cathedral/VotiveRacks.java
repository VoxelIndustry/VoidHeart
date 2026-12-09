package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Which votive rack a Fallen Elder draws on, and what drawing on one gives it: three Novices at a time instead of two, up to eight instead of four, twice
 * as often.
 */
public final class VotiveRacks
{
    public static final int REACH = 12;
    private static final int REACH_DOWN = 4;
    private static final int REACH_UP = 6;
    public static final int RAISED_AT_ONCE = 3;
    public static final int MAX_RAISED = 8;
    /** The share of its usual wait an Elder waits between raisings while it draws on a rack. */
    public static final double INTERVAL_SHARE = 0.5;

    private VotiveRacks()
    {
    }

    /** The nearest lit rack within reach of the creature, or null. */
    public static @Nullable BlockPos litNear(Level level, Entity entity)
    {
        var centre = entity.blockPosition();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int y = -REACH_DOWN; y <= REACH_UP; y++)
        {
            for (int z = -REACH; z <= REACH; z++)
            {
                for (int x = -REACH; x <= REACH; x++)
                {
                    cursor.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
                    var state = level.getBlockState(cursor);
                    if (!state.is(CathedralContent.VOTIVE_RACK) || !state.getValue(VotiveRackBlock.LIT))
                        continue;
                    double distance = cursor.distSqr(centre);
                    if (distance < bestDistance && distance <= REACH * REACH)
                    {
                        bestDistance = distance;
                        best = cursor.immutable();
                    }
                }
            }
        }
        return best;
    }

    /** Flares the rack's flames toward the creature drawing on it. */
    public static void flare(Level level, BlockPos rack, Entity toward)
    {
        double turn = Math.atan2(toward.getZ() - (rack.getZ() + 0.5), toward.getX() - (rack.getX() + 0.5));
        int param = (int) Math.round((turn / (Math.PI * 2)) * 256) & 0xFF;
        level.blockEvent(rack, CathedralContent.VOTIVE_RACK, VotiveRackBlock.FLARE, param);
    }
}
