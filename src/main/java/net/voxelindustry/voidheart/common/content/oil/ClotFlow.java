package net.voxelindustry.voidheart.common.content.oil;

import java.util.ArrayList;
import java.util.List;

/**
 * The blood a Clotting drinker's blows have clotted, each clot flowing back evenly over its own few seconds. Pure, so it is unit tested.
 */
public record ClotFlow(List<Clot> clots)
{
    public static final ClotFlow EMPTY = new ClotFlow(List.of());

    /** Health still to flow back, over the ticks left. */
    public record Clot(float left, int ticksLeft)
    {
    }

    /** What one tick gives back, and what is left to flow. */
    public record Step(float heal, ClotFlow rest)
    {
    }

    public ClotFlow with(float amount, int ticks)
    {
        if (amount <= 0 || ticks <= 0)
            return this;
        var next = new ArrayList<>(clots);
        next.add(new Clot(amount, ticks));
        return new ClotFlow(List.copyOf(next));
    }

    public Step step()
    {
        float heal = 0;
        var rest = new ArrayList<Clot>(clots.size());
        for (var clot : clots)
        {
            float part = clot.left() / clot.ticksLeft();
            heal += part;
            if (clot.ticksLeft() > 1)
                rest.add(new Clot(clot.left() - part, clot.ticksLeft() - 1));
        }
        return new Step(heal, rest.isEmpty() ? EMPTY : new ClotFlow(List.copyOf(rest)));
    }

    public boolean isEmpty()
    {
        return clots.isEmpty();
    }

    /** How far the newest clot has yet to flow, from 1 as it forms to 0 as it ends. */
    public float newestLeft(int ticks)
    {
        return clots.isEmpty() ? 0 : clots.getLast().ticksLeft() / (float) ticks;
    }
}
