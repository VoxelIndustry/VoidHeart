package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the researches standing over the eye go, once the islands are laid out without them: the free place nearest straight above the eye's rim, clear of
 * every research, name and branch of the plan, and of each other. Laid out after the plan rather than in it, so that the islands lie as they always did;
 * only a plan that left no room over the eye parts a little for one, see {@link #hasRoom}.
 */
final class ThresholdPlace
{
    /** How far from straight above the rim a threshold may move to find room, across and up. */
    static final int SEARCH_ACROSS = 90;
    static final int SEARCH_UP     = 120;
    static final int STEP          = 2;

    private ThresholdPlace()
    {
    }

    /** Each threshold's place, in the order given, around the eye at 0, 0. */
    static Map<Identifier, ResearchMapPlan.Spot> place(List<Identifier> thresholds, ResearchMapPlan plan, ResearchMapPlan.Frame frame)
    {
        int node = frame.nodeSize();
        int idealY = overEye(frame);
        var candidates = candidates(frame);
        // Nearest straight above first, a step up weighing as much as a step aside, ties to the left so the same plan always gives the same place
        candidates.sort(Comparator.<ResearchMapPlan.Spot>comparingInt(spot -> spot.x() * spot.x() + (spot.y() - idealY) * (spot.y() - idealY))
                .thenComparingInt(ResearchMapPlan.Spot::x).thenComparingInt(spot -> -spot.y()));

        var placed = new LinkedHashMap<Identifier, ResearchMapPlan.Spot>();
        var roots = new ArrayList<ResearchMapPlan.Link>();
        for (var threshold : thresholds)
        {
            var spot = candidates.stream().filter(candidate -> free(candidate, plan, frame, placed.values()))
                    .filter(candidate -> rootsClear(threshold, candidate, frame, placed.values(), roots)).findFirst()
                    // With no room left on the map it lies over a branch, but still never over another threshold or its root
                    .or(() -> candidates.stream().filter(candidate -> apart(candidate, frame, placed.values()))
                            .filter(candidate -> rootsClear(threshold, candidate, frame, placed.values(), roots)).findFirst())
                    .orElse(new ResearchMapPlan.Spot(0, idealY - placed.size() * (node + ResearchMapPlan.GAP)));
            placed.put(threshold, spot);
            roots.add(root(threshold, spot, frame));
        }
        return placed;
    }

    /** How high a threshold straight above the eye stands, as near its rim as the plan lets a research. */
    static int overEye(ResearchMapPlan.Frame frame)
    {
        return (int) -Math.ceil(frame.eyeHalfHeight() + ResearchMapPlan.GAP + frame.nodeSize() / 2D);
    }

    /** How far across the plan is parted for a threshold, straight above the eye first, then a node further to each side at a time. */
    static List<Integer> partings(ResearchMapPlan.Frame frame)
    {
        int step = frame.nodeSize();
        var partings = new ArrayList<>(List.of(0));
        for (int across = step; across <= SEARCH_ACROSS; across += step)
        {
            partings.add(-across);
            partings.add(across);
        }
        return partings;
    }

    private static List<ResearchMapPlan.Spot> candidates(ResearchMapPlan.Frame frame)
    {
        int idealY = overEye(frame);
        var candidates = new ArrayList<ResearchMapPlan.Spot>();
        for (int up = 0; up <= SEARCH_UP; up += STEP)
            for (int across = -SEARCH_ACROSS; across <= SEARCH_ACROSS; across += STEP)
                candidates.add(new ResearchMapPlan.Spot(across, idealY - up));
        return candidates;
    }

    /** Whether a plan left a threshold any free place over the eye. */
    static boolean hasRoom(ResearchMapPlan plan, ResearchMapPlan.Frame frame)
    {
        return candidates(frame).stream().anyMatch(candidate -> free(candidate, plan, frame, List.of()));
    }

    /** How far from straight above the rim the nearest free place is that a plan left a threshold, endless with none. */
    static double seatAway(ResearchMapPlan plan, ResearchMapPlan.Frame frame)
    {
        return candidates(frame).stream().filter(candidate -> free(candidate, plan, frame, List.of()))
                .mapToDouble(candidate -> Math.hypot(candidate.x(), candidate.y() - overEye(frame))).min().orElse(Double.POSITIVE_INFINITY);
    }

    /** Whether a node centred here touches nothing the plan laid, the eye or a threshold already placed. */
    static boolean free(ResearchMapPlan.Spot spot, ResearchMapPlan plan, ResearchMapPlan.Frame frame, Collection<ResearchMapPlan.Spot> placed)
    {
        int node = frame.nodeSize();
        double half = node / 2D;
        // Kept as clear of the eye as the plan keeps its researches, the rim being an ellipse
        double nearestX = Math.max(0, Math.abs(spot.x()) - half);
        double nearestY = Math.max(0, Math.abs(spot.y()) - half);
        if (Math.hypot(nearestX / (frame.eyeHalfWidth() + ResearchMapPlan.GAP), nearestY / (frame.eyeHalfHeight() + ResearchMapPlan.GAP)) < 1)
            return false;

        int clear = node + ResearchMapPlan.GAP;
        for (var other : plan.nodes().values())
            if (Math.abs(other.x() - spot.x()) < clear && Math.abs(other.y() - spot.y()) < clear)
                return false;
        if (!apart(spot, frame, placed))
            return false;
        for (var name : plan.names().values())
            if (spot.x() + half + ResearchMapPlan.GAP > name.x() && spot.x() - half - ResearchMapPlan.GAP < name.x() + name.width()
                && spot.y() + half + ResearchMapPlan.GAP > name.y() && spot.y() - half - ResearchMapPlan.GAP < name.y() + name.height())
                return false;
        double reach = half + ResearchMapPlan.GAP;
        return plan.links().stream().noneMatch(link -> passes(link, spot, reach));
    }

    /** Whether a node centred here keeps clear of every threshold already placed. */
    private static boolean apart(ResearchMapPlan.Spot spot, ResearchMapPlan.Frame frame, Collection<ResearchMapPlan.Spot> placed)
    {
        int clear = frame.nodeSize() + ResearchMapPlan.GAP;
        return placed.stream().noneMatch(other -> Math.abs(other.x() - spot.x()) < clear && Math.abs(other.y() - spot.y()) < clear);
    }

    /** Whether no root placed before runs under a threshold put here, nor its own root under one placed before. */
    static boolean rootsClear(Identifier threshold, ResearchMapPlan.Spot spot, ResearchMapPlan.Frame frame, Collection<ResearchMapPlan.Spot> placed,
                              List<ResearchMapPlan.Link> roots)
    {
        double reach = frame.nodeSize() / 2D + ResearchMapPlan.GAP;
        var own = root(threshold, spot, frame);
        return roots.stream().noneMatch(root -> passes(root, spot, reach)) && placed.stream().noneMatch(other -> passes(own, other, reach));
    }

    /** Whether a branch comes within reach of a spot. */
    private static boolean passes(ResearchMapPlan.Link link, ResearchMapPlan.Spot spot, double reach)
    {
        for (int i = 0; i + 1 < link.xs().length; i++)
            if (distanceToSegment(spot.x(), spot.y(), link.xs()[i], link.ys()[i], link.xs()[i + 1], link.ys()[i + 1]) < reach)
                return true;
        return false;
    }

    static double distanceToSegment(double px, double py, double ax, double ay, double bx, double by)
    {
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSq = dx * dx + dy * dy;
        double t = lengthSq <= 0 ? 0 : Math.clamp(((px - ax) * dx + (py - ay) * dy) / lengthSq, 0, 1);
        return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }

    /** The straight root from the top of the eye's rim to a threshold, as the plan draws a branch, in as many pieces. */
    static ResearchMapPlan.Link root(Identifier threshold, ResearchMapPlan.Spot spot, ResearchMapPlan.Frame frame)
    {
        double distance = Math.max(1, Math.hypot(spot.x(), spot.y()));
        // Starts on the rim of the eye where the line from its middle to the threshold leaves it, as a branch growing from the eye does
        double rim = 1 / Math.hypot(spot.x() / distance / frame.eyeHalfWidth(), spot.y() / distance / frame.eyeHalfHeight());
        double startX = spot.x() / distance * rim;
        double startY = spot.y() / distance * rim;
        // Ends in the threshold's middle, under its node, as every branch the plan draws does
        double endX = spot.x();
        double endY = spot.y();
        var xs = new float[ResearchMapPlan.LINK_PIECES + 1];
        var ys = new float[ResearchMapPlan.LINK_PIECES + 1];
        for (int i = 0; i <= ResearchMapPlan.LINK_PIECES; i++)
        {
            double t = i / (double) ResearchMapPlan.LINK_PIECES;
            xs[i] = (float) (startX + (endX - startX) * t);
            ys[i] = (float) (startY + (endY - startY) * t);
        }
        return new ResearchMapPlan.Link(null, threshold, xs, ys);
    }
}
