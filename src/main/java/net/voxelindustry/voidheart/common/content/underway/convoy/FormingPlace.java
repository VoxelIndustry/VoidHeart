package net.voxelindustry.voidheart.common.content.underway.convoy;

import java.util.List;
import java.util.OptionalInt;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.BODY_LENGTH;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_FARTHEST;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_LEAST;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_NEAREST;

/**
 * Where down a haunt the convoy forms: a stretch its whole body fits in with no Contravoid field over any of it, best between
 * {@link ConvoyBalance#FORM_NEAREST} and {@link ConvoyBalance#FORM_FARTHEST} from the nearest player and ahead of where that player is headed,
 * else as far from everyone as the haunt allows, but never nearer than {@link ConvoyBalance#FORM_LEAST}.
 */
public final class FormingPlace
{
    /**
     * A player in the haunt.
     *
     * @param along   how far down the haunt they stand
     * @param heading +1 when walking down the haunt, -1 when walking back up it, 0 when standing still
     */
    public record Walker(double along, int heading)
    {
    }

    private static final double IDEAL = (FORM_NEAREST + FORM_FARTHEST) / 2D;

    private FormingPlace()
    {
    }

    /**
     * @param covered for each block down the haunt, whether a field covers it, as {@code ConvoyHaunt.covered} gives
     * @return the block down the haunt where the middle of the convoy's body forms, or empty when it can't form
     */
    public static OptionalInt pick(boolean[] covered, List<Walker> walkers)
    {
        // A block more than its length, so a body laid round the middle block's centre stays inside whichever way it faces
        int window = BODY_LENGTH + 1;
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        int free = 0;
        for (int block = 0; block < covered.length; block++)
        {
            free = covered[block] ? 0 : free + 1;
            if (free < window)
                continue;
            int middle = block + 1 - window + window / 2;
            double score = score(middle + 0.5, walkers);
            if (score > bestScore)
            {
                bestScore = score;
                best = middle;
            }
        }
        return best < 0 || bestScore == Double.NEGATIVE_INFINITY ? OptionalInt.empty() : OptionalInt.of(best);
    }

    private static double score(double place, List<Walker> walkers)
    {
        Walker nearest = null;
        double distance = Double.MAX_VALUE;
        for (var walker : walkers)
        {
            double away = Math.abs(place - walker.along());
            if (away < distance)
            {
                distance = away;
                nearest = walker;
            }
        }
        if (nearest == null)
            return 0;
        if (distance < FORM_LEAST)
            return Double.NEGATIVE_INFINITY;
        if (distance > FORM_FARTHEST || distance < FORM_NEAREST)
            // Outside the band, farther is always better, and always worse than within it
            return -IDEAL * 3 + IDEAL * distance / (distance + IDEAL);
        boolean ahead = nearest.heading() != 0 && Math.signum(place - nearest.along()) == nearest.heading();
        return (ahead ? IDEAL : 0) - Math.abs(distance - IDEAL);
    }
}
