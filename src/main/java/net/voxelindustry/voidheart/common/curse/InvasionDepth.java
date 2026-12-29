package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepGround;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthStage;
import org.jspecify.annotations.Nullable;

/**
 * How deep an invasion reaches into whoever stands in it: its flesh deepens with its breach's stage, and the overcast of a gathering breach reaches
 * them flesh or not, less deep. A keep reaches within its walls, and deeper in its top chamber, and an overgrowth wherever its Verdure lies. Standing in
 * several, the deepest holds. Pure, so it is unit tested.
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
        return of(flesh, overcast, null);
    }

    /**
     * @param keep how far into a keep they stand, or null outside every keep's walls
     */
    public static @Nullable VoidDepth of(@Nullable HarvestStage flesh, @Nullable HarvestStage overcast, @Nullable KeepGround keep)
    {
        return of(flesh, overcast, keep, null);
    }

    /**
     * @param verdure the stage of the overgrowth whose Verdure they stand in, or null outside any
     */
    public static @Nullable VoidDepth of(@Nullable HarvestStage flesh, @Nullable HarvestStage overcast, @Nullable KeepGround keep, @Nullable OvergrowthStage verdure)
    {
        return deeper(deeper(breach(flesh, overcast), keep == null ? null : keep(keep)), verdure == null ? null : verdure(verdure));
    }

    private static @Nullable VoidDepth deeper(@Nullable VoidDepth one, @Nullable VoidDepth other)
    {
        if (one == null || other == null)
            return one == null ? other : one;
        return other.ceiling() > one.ceiling() ? other : one;
    }

    static VoidDepth verdure(OvergrowthStage stage)
    {
        return switch (stage)
        {
            case BLOOM, NURSERY -> CorruptionBalance.VERDURE;
            case ORCHARD -> CorruptionBalance.VERDURE_ORCHARD;
            case CHOIR -> CorruptionBalance.VERDURE_CHOIR;
            case EDEN -> CorruptionBalance.VERDURE_EDEN;
        };
    }

    static VoidDepth keep(KeepGround ground)
    {
        return ground == KeepGround.CHAMBER ? CorruptionBalance.KEEP_CHAMBER : CorruptionBalance.KEEP;
    }

    private static @Nullable VoidDepth breach(@Nullable HarvestStage flesh, @Nullable HarvestStage overcast)
    {
        return deeper(flesh == null ? null : flesh(flesh), overcast == null ? null : overcast(overcast));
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
