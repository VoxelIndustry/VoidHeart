package net.voxelindustry.voidheart.common.curse;

import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Whether a curse strikes and which one. Whether depends on how far corruption stands past what the player bears; which depends only on how high it
 * stands, so someone who bears much and still passes it meets the worst curses, never the mild ones a beginner meets.
 */
public final class CurseGrades
{
    private CurseGrades()
    {
    }

    /**
     * The chance of a strike at one roll: none up to what the player bears, then growing with how far past it they are.
     */
    public static float strikeChance(int level, int tolerance)
    {
        int excess = level - tolerance;
        if (excess <= 0)
            return 0;
        float reach = Math.min(1, (float) excess / CorruptionBalance.FULL_EXCESS);
        return CorruptionBalance.STRIKE_CHANCE_BARELY * (1 - reach) + CorruptionBalance.STRIKE_CHANCE_FULL * reach;
    }

    /**
     * How much a curse graded at {@code grade} weighs at this corruption: fully at its grade, fading to nothing a band away on either side.
     */
    public static float weight(int level, int grade)
    {
        return Math.max(0, 1 - Math.abs(level - grade) / (float) CorruptionBalance.GRADE_BAND);
    }

    /**
     * Picks among the curses that can strike here, by their weight at this corruption. When none of them is near enough to weigh anything, the one
     * graded nearest strikes instead, so a curse held back by the surroundings gives way to its neighbor rather than to nothing.
     *
     * @param roll from 0 to 1
     * @return null only when nothing can strike
     */
    public static <T> @Nullable T pick(int level, List<T> strikable, ToIntFunction<T> grade, float roll)
    {
        if (strikable.isEmpty())
            return null;

        float total = 0;
        for (var curse : strikable)
            total += weight(level, grade.applyAsInt(curse));
        if (!(total > 0))
            return strikable.stream().min(Comparator.comparingInt(curse -> Math.abs(level - grade.applyAsInt(curse)))).orElseThrow();

        float target = Math.clamp(roll, 0, 1) * total;
        T last = null;
        for (var curse : strikable)
        {
            float weight = weight(level, grade.applyAsInt(curse));
            if (weight <= 0)
                continue;
            last = curse;
            target -= weight;
            if (target < 0)
                return curse;
        }
        return last;
    }

    /**
     * Each curse's share of the strikes at this corruption, for the debug commands.
     */
    public static <T> float share(int level, List<T> curses, ToIntFunction<T> grade, T curse)
    {
        float total = 0;
        for (var each : curses)
            total += weight(level, grade.applyAsInt(each));
        return total > 0 ? weight(level, grade.applyAsInt(curse)) / total : 0;
    }
}
