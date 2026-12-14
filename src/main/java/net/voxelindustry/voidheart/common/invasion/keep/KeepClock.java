package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * A keep's clock: minutes of progress, run at full pace while its ground is loaded, slower unloaded, and quicker for each outpost it holds. Pure, so it is
 * unit tested.
 */
public final class KeepClock
{
    private KeepClock()
    {
    }

    /**
     * The progress after some minutes of game time.
     */
    public static double advance(double progress, double minutes, boolean loaded, int outposts)
    {
        if (!(minutes > 0))
            return progress;
        double pace = (loaded ? 1 : KeepBalance.UNLOADED_PACE) * (1 + KeepBalance.OUTPOST_QUICKENING * Math.max(0, outposts));
        return Math.max(0, progress) + minutes * pace;
    }

    /**
     * The last stage whose start the progress has reached.
     */
    public static KeepStage stage(double progress)
    {
        var reached = KeepStage.KEEP;
        for (var stage : KeepStage.values())
        {
            if (progress >= stage.fromMinutes())
                reached = stage;
        }
        return reached;
    }
}
