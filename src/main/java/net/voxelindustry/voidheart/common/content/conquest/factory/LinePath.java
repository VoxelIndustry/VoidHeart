package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The way a drum's chain goes, from the drum's own length of rail to the kiln or to wherever the rail stops: whole unless some of it isn't loaded. */
public record LinePath(List<BlockPos> cells, List<Stop> stops, boolean whole, Map<BlockPos, Integer> places)
{
    public static final int LONGEST = 160;

    public static final LinePath NONE = new LinePath(List.of(), List.of(), true, Map.of());

    /** A station on the way: the place along it of the station's middle, and the middle of its floor, where its tile is. */
    public record Stop(Station station, int cell, BlockPos foot)
    {
    }

    /** A length of rail as it lies, and the station whose middle it is, if any. */
    public record Length(Direction one, Direction other, @Nullable Station station, @Nullable BlockPos foot)
    {
        @Nullable Direction outOf(Direction in)
        {
            return in == one ? other : in == other ? one : null;
        }
    }

    /** What stations have for good: a culture of the richer bloods in a vat, a mould for each part arms sew on. */
    public interface Fittings
    {
        default boolean cultured(Stop vat, AbominationDesign design)
        {
            return true;
        }

        default boolean moulded(Stop arms, AbominationDesign design, AbominationPart part)
        {
            return true;
        }
    }

    public interface Rails
    {
        @Nullable Length at(BlockPos pos);

        boolean isLoaded(BlockPos pos);
    }

    private static LinePath of(List<BlockPos> cells, List<Stop> stops, boolean whole)
    {
        var places = new HashMap<BlockPos, Integer>();
        for (int i = 0; i < cells.size(); i++)
            places.put(cells.get(i), i);
        return new LinePath(List.copyOf(cells), List.copyOf(stops), whole, Map.copyOf(places));
    }

    /** Follows the rail from the length a drum's chain comes out on. */
    public static LinePath walk(Rails rails, BlockPos start, Direction way)
    {
        var cells = new ArrayList<BlockPos>();
        var stops = new ArrayList<Stop>();
        cells.add(start);
        var at = start;
        while (cells.size() < LONGEST)
        {
            at = at.relative(way);
            if (!rails.isLoaded(at))
                return of(cells, stops, false);
            var length = rails.at(at);
            var on = length == null ? null : length.outOf(way.getOpposite());
            if (on == null || cells.contains(at))
                break;
            cells.add(at);
            if (length.station() != null)
                stops.add(new Stop(length.station(), cells.size() - 1, length.foot()));
            if (length.station() == Station.KILN)
                break;
            way = on;
        }
        return of(cells, stops, true);
    }

    public int place(BlockPos pos)
    {
        return places.getOrDefault(pos, -1);
    }

    public @Nullable Stop stopAt(int cell)
    {
        for (var stop : stops)
            if (stop.cell() == cell)
                return stop;
        return null;
    }

    public @Nullable Stop stopAtFoot(BlockPos foot)
    {
        for (var stop : stops)
            if (stop.foot().equals(foot))
                return stop;
        return null;
    }

    /** The way the chain goes at a place, out of it, or into it at the end. */
    public Direction way(int cell)
    {
        if (cells.size() < 2)
            return Direction.NORTH;
        int from = Math.clamp(cell, 0, cells.size() - 2);
        var step = cells.get(from + 1).subtract(cells.get(from));
        return Direction.getApproximateNearest(step.getX(), step.getY(), step.getZ());
    }

    /** The next station of the kind after this one with no other kind between, which could take this one's work off it. */
    @Nullable Stop another(Stop stop)
    {
        int next = stops.indexOf(stop) + 1;
        return next > 0 && next < stops.size() && stops.get(next).station() == stop.station() ? stops.get(next) : null;
    }

    /** Whether a station can do what a body wants of it, going by its kind and what it has for good. */
    public static boolean fits(Stop stop, HungBody body, Fittings fittings)
    {
        return body.wants(stop.station()) && switch (stop.station())
        {
            case VAT -> fittings.cultured(stop, body.design());
            case ARMS -> fittings.moulded(stop, body.design(), body.design().parts().get(body.parts()));
            case DRUM, PRESS, ARMOURY, KILN -> true;
        };
    }

    /** A body as far as the stations from a place on can bring it, or null when they finish it. */
    public @Nullable HungBody unmet(HungBody body, int from, Fittings fittings)
    {
        var left = body;
        for (var stop : stops)
        {
            if (stop.cell() < from)
                continue;
            while (fits(stop, left, fittings))
            {
                if (stop.station() == Station.KILN)
                    return null;
                left = left.done(stop.station());
            }
        }
        return left;
    }

    /** A design with its parts in the order the arms along the way have moulds for them, those none has left to the end. */
    public AbominationDesign ordered(AbominationDesign design, Fittings fittings)
    {
        var left = new ArrayList<>(design.parts());
        var order = new ArrayList<AbominationPart>();
        for (var stop : stops)
            if (stop.station() == Station.ARMS)
                for (var part : List.copyOf(left))
                    if (fittings.moulded(stop, design, part))
                    {
                        left.remove(part);
                        order.add(part);
                    }
        order.addAll(left);
        return order.equals(design.parts()) ? design : design.withParts(order);
    }
}
