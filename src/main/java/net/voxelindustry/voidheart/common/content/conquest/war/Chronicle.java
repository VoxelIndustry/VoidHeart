package net.voxelindustry.voidheart.common.content.conquest.war;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A war's reports as somebody reads them, the latest first. A squad thrown back from one place over and over is told of once, with what undid it most
 * often, until that place changes hands.
 */
public final class Chronicle
{
    /** @param report the latest of those gathered in it, its undoing the commonest of theirs */
    public record Entry(Report report, int times)
    {
    }

    private static final class Gathered
    {
        private Report      report;
        private final int[] undoings = new int[Undoing.values().length];
        private int         times;
        private @Nullable Lesson lesson;
        private boolean     over;

        private void add(Report told)
        {
            times++;
            if (told.undoing() != null)
                undoings[told.undoing().ordinal()]++;
            if (told.lesson() != null)
                lesson = told.lesson();
            report = told;
        }

        private Entry entry()
        {
            var worst = report.undoing();
            for (var undoing : Undoing.values())
                if (worst != null && undoings[undoing.ordinal()] > undoings[worst.ordinal()])
                    worst = undoing;
            return new Entry(new Report(report.second(), report.kind(), report.territory(), report.score(), worst,
                    report.kind() == Report.Kind.LEARNED || worst == Undoing.LEARNED ? lesson : null, report.alarm(), report.aid()), times);
        }
    }

    private final List<Gathered> gathered = new ArrayList<>();
    private List<Entry>          entries  = List.of();
    private int                  heard;

    /** How many reports it was told, which is more than it has entries. */
    public int heard()
    {
        return heard;
    }

    public List<Entry> entries()
    {
        return entries;
    }

    public void hear(List<Report> reports)
    {
        for (var report : reports)
        {
            var same = like(report);
            if (same == null)
                same = new Gathered();
            else
                gathered.remove(same);
            same.add(report);
            gathered.add(same);
            if (changesHands(report.kind()))
                for (var other : gathered)
                    other.over |= other.report.territory() == report.territory();
        }
        heard += reports.size();
        var told = new ArrayList<Entry>();
        for (var one : gathered)
            told.add(one.entry());
        Collections.reverse(told);
        entries = Collections.unmodifiableList(told);
    }

    private static boolean changesHands(Report.Kind kind)
    {
        return kind == Report.Kind.TOOK || kind == Report.Kind.LOST || kind == Report.Kind.RAZED;
    }

    private @Nullable Gathered like(Report report)
    {
        boolean gathers = report.kind() == Report.Kind.FELL_BACK || report.kind() == Report.Kind.BROKE;
        for (int index = gathered.size() - 1; index >= 0; index--)
        {
            var other = gathered.get(index);
            // Squads that land one after the other are one line, but only while nothing comes between them
            if (!gathers && (report.kind() != Report.Kind.LANDED || index < gathered.size() - 1))
                return null;
            if (!other.over && other.report.kind() == report.kind() && other.report.territory() == report.territory()
                    && other.report.score() == report.score())
                return other;
        }
        return null;
    }
}
