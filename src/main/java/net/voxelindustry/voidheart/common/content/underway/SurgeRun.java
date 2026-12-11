package net.voxelindustry.voidheart.common.content.underway;

import java.util.ArrayList;
import java.util.List;

/**
 * The way the water of a burst surge door runs, worked out in the door's own frame: {@code along} the way the surge sweeps, its two leaves at 0 and 1, {@code out} from the door into its
 * gallery, the door at 0, and {@code up} from the air over the floor. The water bursts through the doorway, crosses the gallery to its far wall, then runs along it, a slice of the gallery at a
 * time, until a wall stops it or its reach runs out. It keeps to the gallery: a doorway across from it or beside its path is passed by. Pure, so it can be tested without a world.
 */
public final class SurgeRun
{
    /** How many leaves a door has, side by side along the way it sweeps. */
    public static final int LEAVES = 2;

    private SurgeRun()
    {
    }

    /** Whether water can stand at a place of the door's frame. */
    @FunctionalInterface
    public interface Open
    {
        boolean isOpen(int along, int out, int up);
    }

    /**
     * What the front of the water fills at once: the doorway, a row across the gallery in front of it, or a slice of the gallery along its way.
     *
     * @param cells  each {along, out, up}, its floor cells first
     * @param sweeps whether it runs along the gallery, rather than out from the door
     */
    public record Slice(List<int[]> cells, boolean sweeps)
    {
    }

    /**
     * @param slices  in the order the front reaches them: the doorway, the rows across the gallery, then the gallery's slices along its way
     * @param width   how far out from the door the gallery reaches, its far wall one further
     * @param blocked whether a wall stopped the water, rather than its reach running out
     */
    public record Run(List<Slice> slices, int width, boolean blocked)
    {
        /** @return the slice a place of the door's frame lies in, or -1 when the water never reaches it */
        public int sliceAt(int along, int out)
        {
            if (out < 0 || out > width)
                return -1;
            if (along >= 0 && along < LEAVES)
                return out;
            if (along < LEAVES || out == 0)
                return -1;
            int index = width + 1 + along - LEAVES;
            return index < slices.size() ? index : -1;
        }

        /** @return the last slice, where the water stops */
        public int last()
        {
            return slices.size() - 1;
        }
    }

    /**
     * @param height   how tall the wall of water stands
     * @param reach    how many slices along the gallery it runs at most
     * @param maxWidth the widest gallery it crosses
     */
    public static Run of(Open open, int height, int reach, int maxWidth)
    {
        int ahead = 0;
        while (ahead < maxWidth && (open.isOpen(0, ahead + 1, 0) || open.isOpen(1, ahead + 1, 0)))
            ahead++;
        int beside = 0;
        while (beside < maxWidth && (open.isOpen(LEAVES, beside + 1, 0) || open.isOpen(-1, beside + 1, 0)))
            beside++;
        // A doorway across the gallery is passed by: the gallery's far wall is where its sides end
        int width = beside > 0 ? Math.min(ahead, beside) : ahead;

        var slices = new ArrayList<Slice>();
        var wet = new boolean[width + 2];
        for (int out = 0; out <= width; out++)
        {
            var cells = new ArrayList<int[]>();
            for (int along = 0; along < LEAVES; along++)
            {
                if (open.isOpen(along, out, 0))
                {
                    column(open, along, out, height, cells);
                    wet[out] = true;
                }
            }
            slices.add(new Slice(cells, false));
        }

        boolean blocked = false;
        for (int along = LEAVES; along < LEAVES + reach; along++)
        {
            var floor = new boolean[width + 2];
            boolean any = false;
            for (int out = 1; out <= width; out++)
            {
                if (wet[out] && open.isOpen(along, out, 0))
                {
                    floor[out] = true;
                    any = true;
                }
            }
            if (!any)
            {
                blocked = true;
                break;
            }
            // Round a pillar: water spreads across the slice from where it came in
            for (boolean spread = true; spread; )
            {
                spread = false;
                for (int out = 1; out <= width; out++)
                {
                    if (!floor[out] && (floor[out - 1] || floor[out + 1]) && open.isOpen(along, out, 0))
                    {
                        floor[out] = true;
                        spread = true;
                    }
                }
            }
            var cells = new ArrayList<int[]>();
            for (int out = 1; out <= width; out++)
            {
                if (floor[out])
                    column(open, along, out, height, cells);
            }
            slices.add(new Slice(cells, true));
            wet = floor;
        }
        if (!blocked && !slices.getLast().sweeps())
            blocked = true;
        return new Run(List.copyOf(slices), width, blocked);
    }

    /** Adds a column of water standing on the floor, as tall as the wall of water or as the room over it allows. */
    private static void column(Open open, int along, int out, int height, List<int[]> cells)
    {
        for (int up = 0; up < height && open.isOpen(along, out, up); up++)
            cells.add(new int[] { along, out, up });
    }
}
