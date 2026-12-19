package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The sectors of the Underway: the stations a walk along the lines reaches before a blast gate stops it, and the posts whose galleries lead to them. A
 * sector holds at most one hub, and the way to it is what the signs point out and the line maps draw. From the seed and a district's position alone.
 */
public final class UnderwayWayfinding
{
    /** Far more stations than a sector can hold, even a sealed region's, so a walk always ends. */
    private static final int MOST_STATIONS = 64;
    /** How far along a line to look for a crossing, a little over two regions. */
    private static final int FARTHEST_CROSSING = UnderwayNetwork.REGION * 2 + 2;

    /** Where the way out of a district leads. */
    public enum Lead
    {
        /** Nowhere: an atelier's district, or a hub with no atelier. */
        NONE,
        /** On to the sector's hub. */
        CROSSING,
        /** Towards the nearest hub, which a blast gate shuts off from this sector. */
        SHUT,
        /** From a hub, down the gallery to its atelier. */
        ATELIER
    }

    /**
     * The way out of a district towards its sector's hub.
     *
     * @param direction the side of the district it leaves by, or -1 when it leads to no side: from a hub into its atelier's gallery, or nowhere
     */
    public record Way(int direction, Lead lead)
    {
        static final Way NOWHERE = new Way(-1, Lead.NONE);
    }

    private UnderwayWayfinding()
    {
    }

    public static Way wayOut(long seed, DistrictPos pos)
    {
        if (Ateliers.at(seed, pos) != null)
            return Way.NOWHERE;
        return switch (UnderwayNetwork.nodeAt(seed, pos))
        {
            case HUB -> Ateliers.ofHub(seed, pos) != null ? new Way(-1, Lead.ATELIER) : Way.NOWHERE;
            case POST ->
            {
                var station = wayOut(seed, UnderwayNetwork.stationOf(seed, pos));
                yield new Way(UnderwayNetwork.galleryDirection(seed, pos), station.lead() == Lead.SHUT ? Lead.SHUT : Lead.CROSSING);
            }
            case STATION -> stationWay(seed, pos);
        };
    }

    /** @return the stations and the hub of the sector a line district belongs to, each with the side its way to the hub leaves by, -1 for the hub */
    public static Map<DistrictPos, Integer> stations(long seed, DistrictPos start)
    {
        var towards = new HashMap<DistrictPos, Integer>();
        var queue = new ArrayDeque<DistrictPos>();
        towards.put(start, -1);
        queue.add(start);
        while (!queue.isEmpty() && towards.size() < MOST_STATIONS)
        {
            var at = queue.poll();
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                var next = step(at, direction);
                if (!towards.containsKey(next) && UnderwayNetwork.linkFrom(seed, at, direction).canBeWalked())
                {
                    towards.put(next, -1);
                    queue.add(next);
                }
            }
        }
        var hub = towards.keySet().stream().filter(pos -> UnderwayNetwork.nodeAt(seed, pos) == UnderwayNode.HUB).findFirst();
        if (hub.isEmpty())
            return towards;
        // Walked again from the hub, so each station learns which side its way back leaves by
        var ways = new HashMap<DistrictPos, Integer>();
        ways.put(hub.get(), -1);
        queue.add(hub.get());
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                var next = step(at, direction);
                if (towards.containsKey(next) && !ways.containsKey(next) && UnderwayNetwork.linkFrom(seed, at, direction).canBeWalked())
                {
                    ways.put(next, Compass.opposite(direction));
                    queue.add(next);
                }
            }
        }
        return ways;
    }

    /** @return the hub among a sector's stations, or null when a gate shuts every one off */
    public static DistrictPos hubOf(long seed, Map<DistrictPos, Integer> stations)
    {
        for (var pos : stations.keySet())
        {
            if (UnderwayNetwork.nodeAt(seed, pos) == UnderwayNode.HUB)
                return pos;
        }
        return null;
    }

    private static Way stationWay(long seed, DistrictPos pos)
    {
        var stations = stations(seed, pos);
        if (hubOf(seed, stations) != null)
            return new Way(stations.get(pos), Lead.CROSSING);
        // A sector with no hub is a run of one line: point along it to the nearer crossing, past the gate
        boolean alongX = UnderwayNetwork.isLineRow(seed, pos.z());
        int ahead = alongX ? Compass.EAST : Compass.SOUTH;
        int behind = Compass.opposite(ahead);
        int toAhead = stepsTo(pos, ahead, at -> UnderwayNetwork.nodeAt(seed, at) == UnderwayNode.HUB);
        int toBehind = stepsTo(pos, behind, at -> UnderwayNetwork.nodeAt(seed, at) == UnderwayNode.HUB);
        return new Way(toBehind < toAhead ? behind : ahead, Lead.SHUT);
    }

    private static int stepsTo(DistrictPos from, int direction, Predicate<DistrictPos> found)
    {
        for (int steps = 1; steps <= FARTHEST_CROSSING; steps++)
        {
            if (found.test(new DistrictPos(from.x() + Compass.dx(direction) * steps, from.z() + Compass.dz(direction) * steps)))
                return steps;
        }
        return Integer.MAX_VALUE;
    }

    static DistrictPos step(DistrictPos pos, int direction)
    {
        return new DistrictPos(pos.x() + Compass.dx(direction), pos.z() + Compass.dz(direction));
    }

    /** @return the posts whose galleries lead to one of these stations */
    public static List<DistrictPos> posts(long seed, Map<DistrictPos, Integer> stations)
    {
        var posts = new ArrayList<DistrictPos>();
        for (var station : stations.keySet())
        {
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                for (int steps = 1; steps <= UnderwayNetwork.REGION; steps++)
                {
                    var at = new DistrictPos(station.x() + Compass.dx(direction) * steps, station.z() + Compass.dz(direction) * steps);
                    if (UnderwayNetwork.nodeAt(seed, at).isOnLine())
                        break;
                    if (Ateliers.at(seed, at) == null && UnderwayNetwork.stationOf(seed, at).equals(station))
                        posts.add(at);
                }
            }
        }
        return posts;
    }

    /** @return the atelier a sector's hub leads to, or null when it has none */
    public static AtelierSite atelierOf(long seed, Map<DistrictPos, Integer> stations)
    {
        var hub = hubOf(seed, stations);
        return hub == null ? null : Ateliers.ofHub(seed, hub);
    }
}
