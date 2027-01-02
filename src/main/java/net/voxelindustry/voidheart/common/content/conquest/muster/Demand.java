package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Which score a drum starts next while perches call on it: first what their squads lack now, then as many again for the squads after, nothing beyond. */
public record Demand(List<AbominationDesign> lacking, List<AbominationDesign> next)
{
    /** The place of the score to start, or -1 with enough made of all. A score its line can't make is given as null. */
    public int pick(List<@Nullable AbominationDesign> scores, List<AbominationDesign> made, int turn)
    {
        int now = pick(scores, made, turn, false);
        return now >= 0 ? now : pick(scores, made, turn, true);
    }

    private int pick(List<@Nullable AbominationDesign> scores, List<AbominationDesign> made, int turn, boolean ahead)
    {
        for (int tried = 0; tried < scores.size(); tried++)
        {
            int slot = (turn + tried) % scores.size();
            var score = scores.get(slot);
            if (score != null && count(made, score) < count(lacking, score) + (ahead ? count(next, score) : 0))
                return slot;
        }
        return -1;
    }

    private static long count(List<AbominationDesign> among, AbominationDesign design)
    {
        return among.stream().filter(one -> Roll.same(one, design)).count();
    }
}
