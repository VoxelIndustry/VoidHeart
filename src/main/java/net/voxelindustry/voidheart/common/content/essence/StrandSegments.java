package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The stretches of essence along one strand from a source to what it feeds. While essence flows, a live stretch grows from the source toward the
 * target and stays rooted at the source. Once it stops, the stretch is cut loose: its head runs on to the target and its tail follows it there, so a
 * strand always empties forward, into what it fed, however far it had grown. Flow coming back while a cut stretch is still on its way grows a new one
 * behind it.
 */
public final class StrandSegments
{
    private static final int TAIL      = 0;
    private static final int HEAD      = 1;
    private static final int LAST_TAIL = 2;
    private static final int LAST_HEAD = 3;

    private final int length;
    // Oldest first, the live one, if any, last
    private final List<int[]> stretches = new ArrayList<>();
    private boolean live;

    /**
     * @param length ticks a stretch takes to cross the whole strand
     */
    public StrandSegments(int length)
    {
        this.length = length;
    }

    /**
     * Steps the strand one tick.
     *
     * @return whether anything is left to draw
     */
    public boolean tick(boolean flowing)
    {
        if (flowing && !live)
        {
            stretches.add(new int[4]);
            live = true;
        }
        else if (!flowing)
            live = false;

        var iterator = stretches.iterator();
        while (iterator.hasNext())
        {
            var stretch = iterator.next();
            var rooted = live && !iterator.hasNext();
            // Gone once it has run into the target and was drawn there for a tick
            if (!rooted && stretch[TAIL] >= stretch[HEAD] && stretch[LAST_TAIL] >= stretch[LAST_HEAD])
            {
                iterator.remove();
                continue;
            }
            stretch[LAST_TAIL] = stretch[TAIL];
            stretch[LAST_HEAD] = stretch[HEAD];
            stretch[HEAD] = Math.min(length, stretch[HEAD] + 1);
            if (!rooted)
                stretch[TAIL] = Math.min(stretch[HEAD], stretch[TAIL] + 1);
        }
        return !stretches.isEmpty();
    }

    /**
     * @return each stretch as shares of the way from the source, oldest first
     */
    public List<Segment> segments(float partialTicks)
    {
        var segments = new ArrayList<Segment>(stretches.size());
        for (var i = 0; i < stretches.size(); i++)
        {
            var stretch = stretches.get(i);
            segments.add(new Segment(Mth.lerp(partialTicks, stretch[LAST_TAIL], stretch[TAIL]) / length,
                    Mth.lerp(partialTicks, stretch[LAST_HEAD], stretch[HEAD]) / length, live && i == stretches.size() - 1));
        }
        return segments;
    }

    /**
     * One stretch of a strand.
     *
     * @param tail 0 at the source, 1 at the target
     * @param head 0 at the source, 1 at the target
     * @param live whether essence still flows into it, rooting it at the source
     */
    public record Segment(float tail, float head, boolean live)
    {
    }
}
