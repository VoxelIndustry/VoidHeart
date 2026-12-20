package net.voxelindustry.voidheart.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution.Leg;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution.LegEnd;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * When the trace pulse of a failing forge reaches each part of its build, worked out from the walk alone. A spark leaves the forge along its track and,
 * at each focus it reaches, one more leaves by each input the walk followed; each runs on to what ends its leg. Passing a fault along its way it sputters,
 * and a fault no leg passes flares as the pulse starts. Times are in ticks from the pulse's start.
 */
public final class ForgeTrace
{
    /** Blocks a spark covers in a tick. */
    public static final float SPEED       = 0.6F;
    /** Ticks a leg's end shows once its spark arrives: the glint, the flare or the fizzle. */
    public static final int   END_TICKS   = 10;
    /** Ticks of stillness after the last end, before the next pulse. */
    public static final int   PAUSE_TICKS = 20;
    /** The shortest a pulse lasts, so a small build does not flicker with them. */
    public static final int   MIN_PERIOD  = 60;
    /** How far to either side of its line a track's pairs reach. */
    private static final int  REACH       = 2;
    /** A focus's inputs leading back to an earlier one would wait forever; no build is this deep. */
    private static final int  MAX_DEPTH   = 64;

    private ForgeTrace()
    {
    }

    /**
     * @param start ticks from the pulse's start when its spark leaves the origin
     * @param end   how it ends, broken when a fault stands on what ends it
     */
    public record Run(Leg leg, float start, LegEnd end)
    {
        public float arrival()
        {
            return start + leg.length() / SPEED;
        }

        /**
         * @return how far out the spark is at the time, past its length once it has arrived
         */
        public float headAt(float time)
        {
            return (time - start) * SPEED;
        }
    }

    /**
     * A fault the pulse shows apart from a leg's end, at the time it does: a sputter as a spark passes, or a flare as the pulse starts.
     */
    public record Mark(BlockPos at, float time, boolean flare)
    {
    }

    public record Plan(List<Run> runs, List<Mark> marks, int period)
    {
    }

    public static Plan plan(BeamResolution walk, BlockPos forge)
    {
        var ends = new HashMap<BlockPos, Leg>();
        for (var leg : walk.legs())
        {
            if (leg.at() != null)
                ends.putIfAbsent(leg.at(), leg);
        }
        var faulted = new HashSet<BlockPos>();
        for (var fault : walk.faults())
        {
            if (fault.at() != null)
                faulted.add(fault.at());
        }

        var starts = new HashMap<Leg, Float>();
        var runs = new ArrayList<Run>();
        for (var leg : walk.legs())
        {
            var end = leg.end() == LegEnd.SOUND && faulted.contains(leg.at()) ? LegEnd.BROKEN : leg.end();
            runs.add(new Run(leg, start(leg, forge, ends, starts, 0), end));
        }

        var marks = new ArrayList<Mark>();
        for (var fault : walk.faults())
        {
            if (fault.at() == null || ends.containsKey(fault.at()))
                continue;
            marks.add(mark(fault, runs));
        }

        var last = 0F;
        for (var run : runs)
            last = Math.max(last, run.arrival());
        for (var mark : marks)
            last = Math.max(last, mark.time());
        var period = Math.max(MIN_PERIOD, (int) Math.ceil(last) + END_TICKS + PAUSE_TICKS);
        return new Plan(List.copyOf(runs), List.copyOf(marks), period);
    }

    /**
     * A leg leaves its origin when the spark of the leg ending there arrives, or as the pulse starts from the forge.
     */
    private static float start(Leg leg, BlockPos forge, Map<BlockPos, Leg> ends, Map<Leg, Float> starts, int depth)
    {
        var known = starts.get(leg);
        if (known != null)
            return known;
        var parent = ends.get(leg.origin());
        var start = leg.origin().equals(forge) || parent == null || parent == leg || depth >= MAX_DEPTH ? 0F
                : start(parent, forge, ends, starts, depth + 1) + parent.length() / SPEED;
        starts.put(leg, start);
        return start;
    }

    /**
     * The first leg whose reach holds the fault's block sputters there as its spark passes; a fault no leg reaches flares at once.
     */
    private static Mark mark(FormationFault fault, List<Run> runs)
    {
        var at = fault.at();
        for (var run : runs)
        {
            var leg = run.leg();
            var offset = at.subtract(leg.origin());
            var along = along(offset, leg.direction());
            var aside = along(offset, leg.direction().getClockWise());
            var up = offset.getY();
            if (along >= 0 && along <= leg.length() && Math.abs(aside) <= REACH && up >= -1 && up <= REACH)
                return new Mark(at, run.start() + along / SPEED, false);
        }
        return new Mark(at, 0, true);
    }

    private static int along(BlockPos offset, Direction d)
    {
        return offset.getX() * d.getStepX() + offset.getZ() * d.getStepZ();
    }
}
