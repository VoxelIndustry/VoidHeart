package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * Which pass a Wyvern makes at its foe: its breath at anyone, a snatch at one small enough standing under open sky, and a lance pass only while it carries
 * its rider and the ground round its foe lets it fly low. It never makes the same pass twice running while another is open to it. Pure, so it is unit tested.
 */
public final class WyvernTactics
{
    public enum Move
    {
        BREATH(3),
        SNATCH(2),
        LANCE(2);

        final int weight;

        Move(int weight)
        {
            this.weight = weight;
        }
    }

    private WyvernTactics()
    {
    }

    /**
     * @param rider      whether its Knight still rides it
     * @param snatchable whether its foe is small enough and stands on the ground under open sky
     * @param lowClear   whether it can fly low over its foe
     * @param last       the pass it made last, or null
     * @param roll       a number from 0 to 1
     */
    public static Move choose(boolean rider, boolean snatchable, boolean lowClear, @Nullable Move last, double roll)
    {
        var open = new ArrayList<Move>();
        open.add(Move.BREATH);
        if (snatchable)
            open.add(Move.SNATCH);
        if (rider && lowClear)
            open.add(Move.LANCE);
        if (open.size() > 1 && last != null)
            open.remove(last);
        int total = 0;
        for (var move : open)
            total += move.weight;
        double pick = Math.min(Math.max(roll, 0), 0.999999) * total;
        for (var move : open)
        {
            pick -= move.weight;
            if (pick < 0)
                return move;
        }
        return open.getLast();
    }
}
