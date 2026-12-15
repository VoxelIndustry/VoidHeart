package net.voxelindustry.voidheart.common.ley;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * Flow and taint on the overworld lattice. The real flow, with tides, awakening and the taint penalty, installs itself through {@link Ley#install}.
 */
public interface LeyFlowProvider
{
    /**
     * Flow on the nearest line or node, 0 off the lattice or outside the overworld.
     */
    double lineFlowAt(ServerLevel level, BlockPos pos);

    Optional<LeyEdge> lineNear(ServerLevel level, BlockPos pos, int maxDistance);

    /**
     * Stones and spikes share a line, upstream first. Returns what was granted.
     */
    double claim(ServerLevel level, BlockPos claimant, double amount);

    /**
     * Gives back what the claimant was granted. A provider that holds no claims has nothing to give back.
     */
    default void release(ServerLevel level, BlockPos claimant)
    {
    }

    float taint(ServerLevel level, long nodeId);

    void addTaint(ServerLevel level, long nodeId, float amount);

    /**
     * As {@link #addTaint(ServerLevel, long, float)}, naming the player the gain came from. A provider that keeps no names ignores it.
     */
    default void addTaint(ServerLevel level, long nodeId, float amount, @Nullable UUID player)
    {
        addTaint(level, nodeId, amount);
    }

    TaintStage stage(ServerLevel level, long nodeId);
}
