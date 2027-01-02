package net.voxelindustry.voidheart.common.content.conquest.war;

public enum Alarm
{
    UNAWARE(0, 0, 0),
    ROUSED(0.001, 0.5, 0.2),
    MUSTERED(0.15, 1, 0.6),
    UNITED(0.38, 1.3, 0.9),
    DESPERATE(0.7, 1.6, 1);

    final double lostShare;
    final double musterPace;
    final double learning;

    Alarm(double lostShare, double musterPace, double learning)
    {
        this.lostShare = lostShare;
        this.musterPace = musterPace;
        this.learning = learning;
    }

    /** A war that drags on rouses a world as losses do, so an army that only sits in its landing is come for in the end. */
    static Alarm of(double lostShare, double stagesByTime)
    {
        var alarm = UNAWARE;
        for (var stage : values())
            if (lostShare >= stage.lostShare || stagesByTime >= stage.ordinal())
                alarm = stage;
        return alarm;
    }

    boolean atLeast(Alarm other)
    {
        return compareTo(other) >= 0;
    }
}
