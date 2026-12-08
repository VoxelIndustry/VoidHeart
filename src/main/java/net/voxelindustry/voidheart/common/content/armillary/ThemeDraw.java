package net.voxelindustry.voidheart.common.content.armillary;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Picks the theme of an armillary's next find. The theme it found last never comes again straight away; every other weighs as many finds as have
 * passed since it was last found, so one long unseen grows likelier with each find and one just found starts low again. A theme never found counts
 * as found just before the first find, so a new armillary starts even.
 */
final class ThemeDraw
{
    private ThemeDraw()
    {
    }

    /**
     * @param candidates the themes that come in the size being found
     * @param lastFound  for each theme, the number of the find that last turned it up
     * @param find       the number of this find, counted from 0
     */
    static DungeonTheme pick(List<DungeonTheme> candidates, Map<DungeonTheme, Integer> lastFound, int find, RandomSource random)
    {
        var latest = latest(lastFound);
        int[] weights = new int[candidates.size()];
        int total = 0;
        for (int index = 0; index < weights.length; index++)
        {
            var theme = candidates.get(index);
            weights[index] = theme == latest ? 0 : sinceFound(theme, lastFound, find);
            total += weights[index];
        }
        // Only the last theme comes in this size
        if (total <= 0)
            return candidates.get(random.nextInt(candidates.size()));

        int roll = random.nextInt(total);
        for (int index = 0; index < weights.length; index++)
        {
            roll -= weights[index];
            if (roll < 0)
                return candidates.get(index);
        }
        return candidates.getLast();
    }

    static int sinceFound(DungeonTheme theme, Map<DungeonTheme, Integer> lastFound, int find)
    {
        return Math.max(1, find - lastFound.getOrDefault(theme, -1));
    }

    static @Nullable DungeonTheme latest(Map<DungeonTheme, Integer> lastFound)
    {
        @Nullable DungeonTheme latest = null;
        int at = Integer.MIN_VALUE;
        for (var entry : lastFound.entrySet())
        {
            if (entry.getValue() > at)
            {
                at = entry.getValue();
                latest = entry.getKey();
            }
        }
        return latest;
    }
}
