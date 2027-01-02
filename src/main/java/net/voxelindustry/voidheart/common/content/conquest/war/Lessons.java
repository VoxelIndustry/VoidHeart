package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.conquest.world.Strength;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How well a world has learned each lesson, from 0 to 1, going by the share of the army it answers: one of a kind is soon met by its undoing, a varied one
 * hardly is.
 */
final class Lessons
{
    private final double[] learned = new double[Lesson.values().length];
    private final double   pace;

    Lessons(WorldSpec spec)
    {
        double learns = switch (spec.people())
        {
            case WILDS -> 0;
            case MACHINES -> 2;
            default -> 1;
        };
        pace = learns * (spec.has(Strength.GOOD_SCOUTS) ? 2 : 1);
    }

    List<Double> saved()
    {
        return Arrays.stream(learned).boxed().toList();
    }

    void lay(List<Double> saved)
    {
        for (int lesson = 0; lesson < Math.min(saved.size(), learned.length); lesson++)
            learned[lesson] = saved.get(lesson);
    }

    double of(Lesson lesson)
    {
        return learned[lesson.ordinal()];
    }

    /** What a blow on this body is multiplied by. */
    double against(Troop body)
    {
        double harder = 1;
        for (var lesson : Lesson.values())
            if (lesson != Lesson.PAVISES && lesson.answers(body))
                harder += WarBalance.LESSON_WORTH * of(lesson);
        return harder;
    }

    /** The one that tells the most against a squad, or null where none does. */
    @Nullable Lesson worstFor(Squad squad)
    {
        Lesson worst = null;
        for (var lesson : Lesson.values())
            if (lesson != Lesson.PAVISES && of(lesson) > (worst == null ? 0 : of(worst)) && squad.ranks.stream().anyMatch(rank -> lesson.answers(rank.troop)))
                worst = lesson;
        return worst;
    }

    /** What is left of the shots of a body that spits. */
    double throughPavises()
    {
        return 1 - WarBalance.PAVISES_STOP * of(Lesson.PAVISES);
    }

    /** @return the lessons only now learned well enough to be told of */
    List<Lesson> learn(List<Squad> army, Alarm alarm)
    {
        double whole = 0;
        var answered = new double[learned.length];
        for (var squad : army)
        {
            for (var rank : squad.ranks)
            {
                double body = rank.count() * rank.troop.width();
                whole += body;
                for (var lesson : Lesson.values())
                    if (lesson.answers(rank.troop))
                        answered[lesson.ordinal()] += body;
            }
        }
        if (whole == 0)
            return List.of();
        var told = new ArrayList<Lesson>();
        for (var lesson : Lesson.values())
        {
            int index = lesson.ordinal();
            double before = learned[index];
            double due = answered[index] / whole * alarm.learning;
            learned[index] += (due - before) * Math.min(1, pace * WarBalance.ORDERS_EVERY / WarBalance.LEARNS_IN);
            if (before < WarBalance.LEARNED && learned[index] >= WarBalance.LEARNED)
                told.add(lesson);
        }
        return told;
    }
}
