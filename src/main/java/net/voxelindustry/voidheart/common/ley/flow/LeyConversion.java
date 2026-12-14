package net.voxelindustry.voidheart.common.ley.flow;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.ley.Ley;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The one way ley is turned into something else. Using ley as ley never taints, so stones claim through {@link Ley#claim};
 * a spike converts through here, and its node takes taint from the share of its flow converted on it and its lines.
 */
public final class LeyConversion
{
    private LeyConversion()
    {
    }

    /**
     * Claims ley like {@link Ley#claim}, upstream first, and counts what was granted as converted on the claimant's node,
     * or on the upstream node of the line it stands on. Call it every tick while converting.
     *
     * @return the ley granted this tick
     */
    public static double convert(ServerLevel level, BlockPos claimant, double amount)
    {
        return convert(level, claimant, amount, 1);
    }

    /**
     * Converts as {@link #convert(ServerLevel, BlockPos, double)}, the taint it causes scaled by how greedily it draws.
     */
    public static double convert(ServerLevel level, BlockPos claimant, double amount, double taintWeight)
    {
        return convert(level, claimant, amount, taintWeight, null);
    }

    /**
     * As {@link #convert(ServerLevel, BlockPos, double, double)}, naming whose converter it is, so the taint it causes is theirs. Null credits nobody.
     */
    public static double convert(ServerLevel level, BlockPos claimant, double amount, double taintWeight, @Nullable UUID owner)
    {
        double granted = Ley.claim(level, claimant, amount);
        if (granted > 0)
        {
            LeyTopology.get(level)
                    .map(topology -> topology.attachment(claimant.getX(), claimant.getZ()))
                    .filter(attachment -> !attachment.isNone())
                    .ifPresent(attachment -> LeyTaint.recordConversion(attachment.sourceNode(), granted, taintWeight, owner));
        }
        return granted;
    }
}
