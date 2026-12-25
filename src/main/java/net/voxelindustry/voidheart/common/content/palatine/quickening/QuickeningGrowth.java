package net.voxelindustry.voidheart.common.content.palatine.quickening;

import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart.State;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * How it comes into the world: one limb at a time, in an order of its own each time. Every wave of the halls' breath that passes sets the limb it is growing
 * hard and starts the next; one cut away before the wave waits its turn again behind the rest. With all five hard it is whole.
 */
public final class QuickeningGrowth
{
    private final ArrayDeque<QuickPart> waiting;
    private @Nullable QuickPart soft;
    private int packed;

    public QuickeningGrowth(long seed)
    {
        var order = new ArrayList<>(List.of(QuickPart.values()));
        Collections.shuffle(order, new Random(seed));
        waiting = new ArrayDeque<>(order);
    }

    /** The limb it is growing, or null between two. */
    public @Nullable QuickPart soft()
    {
        return soft;
    }

    public State state(QuickPart part)
    {
        return part.in(packed);
    }

    /** Every limb's state in one number, see {@link QuickPart#in}. */
    public int packed()
    {
        return packed;
    }

    public int hard()
    {
        int hard = 0;
        for (var part : QuickPart.values())
            hard += state(part) == State.HARD ? 1 : 0;
        return hard;
    }

    public boolean isWhole()
    {
        return hard() == QuickPart.values().length;
    }

    /** Starts the next limb, unless one is growing already. */
    public @Nullable QuickPart sprout()
    {
        if (soft != null || waiting.isEmpty())
            return null;
        soft = waiting.poll();
        packed = soft.with(packed, State.SOFT);
        return soft;
    }

    /** A wave of the breath passes. */
    public @Nullable QuickPart wave()
    {
        var set = soft;
        if (set != null)
            packed = set.with(packed, State.HARD);
        soft = null;
        return set;
    }

    /** The limb it was growing is cut away. */
    public @Nullable QuickPart cut()
    {
        var cut = soft;
        if (cut != null)
        {
            packed = cut.with(packed, State.ABSENT);
            waiting.addLast(cut);
        }
        soft = null;
        return cut;
    }

    /** Has it grow this limb next, for review. */
    void prefer(QuickPart part)
    {
        if (waiting.remove(part))
            waiting.addFirst(part);
    }
}
