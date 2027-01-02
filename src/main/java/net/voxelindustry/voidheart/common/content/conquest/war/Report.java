package net.voxelindustry.voidheart.common.content.conquest.war;

import org.jspecify.annotations.Nullable;

/** One line of a war's chronicle. The lesson is the one learned, or the one that undid the squad it tells of. */
public record Report(int second, Kind kind, int territory, int score, @Nullable Undoing undoing, @Nullable Lesson lesson,
                     @Nullable Alarm alarm, @Nullable Aid aid)
{
    public static final int NOWHERE = Squad.NOWHERE;

    public enum Kind
    {
        LANDED,
        TOOK,
        LOST,
        RAZED,
        FELL_BACK,
        BROKE,
        ALARM,
        CHAMPION_ROSE,
        CHAMPION_FELL,
        LANDING_FELL,
        STEEPED,
        LEARNED,
        WON,
        CAST,
        STORM_HELD
    }

    public Report(int second, Kind kind, int territory, int score, @Nullable Undoing undoing, @Nullable Lesson lesson, @Nullable Alarm alarm)
    {
        this(second, kind, territory, score, undoing, lesson, alarm, null);
    }

    /** What may be told of it: where a champion rises from is for the army's own eyes to find. */
    public Report told()
    {
        return kind == Kind.CHAMPION_ROSE ? new Report(second, kind, NOWHERE, score, undoing, lesson, alarm) : this;
    }
}
