package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import org.jspecify.annotations.Nullable;

/**
 * How deep an invasion reaches into whoever stands in it: its flesh deepens with its breach's stage, and the overcast of a gathering breach reaches
 * them flesh or not, less deep. Standing under both, the deeper holds. Pure, so it is unit tested.
 */
public final class InvasionDepth
{
    private InvasionDepth()
    {
    }

    /**
     * @param flesh    the stage of the breach whose flesh is underfoot, or null off any
     * @param overcast the furthest stage of the gathering breaches overhead, or null under none
     * @return the depth, or null out of every invasion's reach
     */
    public static @Nullable VoidDepth of(@Nullable HarvestStage flesh, @Nullable HarvestStage overcast)
    {
        var onFlesh = flesh == null ? null : flesh(flesh);
        var under = overcast == null ? null : overcast(overcast);
        if (onFlesh == null)
            return under;
        if (under == null)
            return onFlesh;
        return under.ceiling() > onFlesh.ceiling() ? under : onFlesh;
    }

    static VoidDepth flesh(HarvestStage stage)
    {
        return switch (stage)
        {
            case RIBCAGE, GATHERING -> CorruptionBalance.BREACH;
            case CALL -> CorruptionBalance.BREACH_CALL;
            case DESCENT -> CorruptionBalance.BREACH_DESCENT;
            case HARVEST -> CorruptionBalance.BREACH_HARVEST;
        };
    }

    static @Nullable VoidDepth overcast(HarvestStage stage)
    {
        if (!stage.atLeast(HarvestStage.GATHERING))
            return null;
        return stage.atLeast(HarvestStage.CALL) ? CorruptionBalance.OVERCAST_CALLED : CorruptionBalance.OVERCAST;
    }
}
