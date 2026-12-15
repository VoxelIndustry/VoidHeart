package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.keep.KeepGround;
import org.jspecify.annotations.Nullable;

/**
 * How deep an invasion reaches into whoever stands in it: its flesh deepens with its breach's stage, and the overcast of a gathering breach reaches
 * them flesh or not, less deep. A keep reaches within its walls, and deeper in its top chamber. Standing in several, the deepest holds. Pure, so it is
 * unit tested.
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
        var breach = breach(flesh, overcast);
        var inKeep = keep == null ? null : keep(keep);
        if (inKeep == null)
            return breach;
        if (breach == null)
            return inKeep;
        return inKeep.ceiling() > breach.ceiling() ? inKeep : breach;
    }

    static VoidDepth keep(KeepGround ground)
    {
        return ground == KeepGround.CHAMBER ? CorruptionBalance.KEEP_CHAMBER : CorruptionBalance.KEEP;
    }

    private static @Nullable VoidDepth breach(@Nullable HarvestStage flesh, @Nullable HarvestStage overcast)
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
