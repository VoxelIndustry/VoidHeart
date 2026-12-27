package net.voxelindustry.voidheart.common.content.stainedglass;

import org.jspecify.annotations.Nullable;

/**
 * Where a window goes when it is set in by any block of its opening: of the ways it can lie over that block with nothing in its way, the one with the most
 * of its rim against something, so that it drops into an opening of its size wherever in it one clicks. In the open it stands on the block clicked, its
 * middle there.
 */
public final class GlassFitting
{
    /** What stands round the block clicked, by steps to the right and up from it. */
    @FunctionalInterface
    public interface Surroundings
    {
        boolean free(int across, int up);
    }

    /** The window's tile that lies on the block clicked. */
    public record Fit(int column, int row)
    {
    }

    private GlassFitting()
    {
    }

    /**
     * @param hangs whether the block was clicked from under, so that with nothing to choose between the window hangs down from it
     */
    public static @Nullable Fit of(StainedGlass glass, Surroundings around, boolean hangs)
    {
        Fit best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int row = 0; row < glass.height(); row++)
        {
            for (int column = 0; column < glass.width(); column++)
            {
                if (!fits(glass, around, -column, -row))
                    continue;
                // Ties go to the lowest place, or the highest if it hangs, and then the most central
                double off = Math.abs(hangs ? glass.height() - 1 - row : row) * 0.05 + Math.abs(column - (glass.width() - 1) / 2.0) * 0.005 + column * 0.0001;
                double score = held(glass, around, -column, -row) - off;
                if (score > bestScore)
                {
                    bestScore = score;
                    best = new Fit(column, row);
                }
            }
        }
        return best;
    }

    private static boolean fits(StainedGlass glass, Surroundings around, int left, int bottom)
    {
        for (int row = 0; row < glass.height(); row++)
            for (int column = 0; column < glass.width(); column++)
                if (!around.free(left + column, bottom + row))
                    return false;
        return true;
    }

    /** How many blocks round the window's rim have something in them. */
    private static int held(StainedGlass glass, Surroundings around, int left, int bottom)
    {
        int held = 0;
        for (int row = 0; row < glass.height(); row++)
            held += (around.free(left - 1, bottom + row) ? 0 : 1) + (around.free(left + glass.width(), bottom + row) ? 0 : 1);
        for (int column = 0; column < glass.width(); column++)
            held += (around.free(left + column, bottom - 1) ? 0 : 1) + (around.free(left + column, bottom + glass.height()) ? 0 : 1);
        return held;
    }
}
