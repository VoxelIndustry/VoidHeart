package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.screen.ResearchMapPlan.Link;
import net.voxelindustry.voidheart.common.content.research.Research;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What can be counted of a laid out map: branches crossing, how long branches are and how far each research is from its nearest neighbour.
 */
final class ResearchMapMeasure
{
    /** How many pieces at the end of two branches meeting at a research are let to touch there. */
    private static final int SHARED = 3;

    private ResearchMapMeasure()
    {
    }

    /** Lowest, mean and highest of a set of lengths. */
    record Spread(double least, double mean, double most)
    {
        static Spread of(List<Double> values)
        {
            return new Spread(values.stream().mapToDouble(Double::doubleValue).min().orElse(0), values.stream().mapToDouble(Double::doubleValue).average().orElse(0),
                    values.stream().mapToDouble(Double::doubleValue).max().orElse(0));
        }

        @Override
        public String toString()
        {
            return String.format("%.0f / %.0f / %.0f", least, mean, most);
        }
    }

    /** Every pair of branches that cross as drawn, named by the research each leads to. */
    static List<String> crossings(ResearchMapPlan plan, Map<Identifier, Research> tree)
    {
        var found = new ArrayList<String>();
        var links = plan.links().stream().filter(link -> isBranch(plan, link)).toList();
        for (int a = 0; a < links.size(); a++)
        {
            for (int b = a + 1; b < links.size(); b++)
            {
                if (cross(links.get(a), links.get(b)))
                    found.add(links.get(a).child().getPath() + " x " + links.get(b).child().getPath());
            }
        }
        return found;
    }

    /** Whether a link is the branch its research hangs from, rather than a further requirement drawn over the tree. */
    static boolean isBranch(ResearchMapPlan plan, Link link)
    {
        return link.parent() == null || link.parent().equals(plan.parentOf(link.child()));
    }

    private static boolean cross(Link first, Link second)
    {
        int pieces = first.xs().length - 1;
        boolean sameStart = first.parent() != null && first.parent().equals(second.parent());
        boolean firstIntoSecond = first.child().equals(second.parent());
        boolean secondIntoFirst = second.child().equals(first.parent());
        for (int i = 0; i < pieces; i++)
        {
            for (int j = 0; j < pieces; j++)
            {
                if (sameStart && i < SHARED && j < SHARED || firstIntoSecond && i >= pieces - SHARED && j < SHARED || secondIntoFirst && j >= pieces - SHARED && i < SHARED)
                    continue;
                if (ResearchMapRoutes.meet(first.xs()[i], first.ys()[i], first.xs()[i + 1], first.ys()[i + 1], second.xs()[j], second.ys()[j], second.xs()[j + 1],
                        second.ys()[j + 1]))
                    return true;
            }
        }
        return false;
    }

    /** How long the branches between two researches are, middle to middle. */
    static Spread branches(ResearchMapPlan plan)
    {
        return lengths(plan, false);
    }

    /** How long the branches are against a branch's usual length, each measured against its own: a grape hung further out is meant to be longer. */
    static Spread stretches(ResearchMapPlan plan)
    {
        return lengths(plan, true);
    }

    private static Spread lengths(ResearchMapPlan plan, boolean ownLength)
    {
        var lengths = new ArrayList<Double>();
        plan.nodes().forEach((id, node) ->
        {
            var parent = plan.parentOf(id);
            if (parent != null)
                lengths.add(Math.hypot(node.x() - plan.nodes().get(parent).x(), node.y() - plan.nodes().get(parent).y()) * (ownLength ? ResearchMapPlan.REACH / plan.restOf(id) : 1));
        });
        return Spread.of(lengths);
    }

    /** How far each research is from the one nearest to it. */
    static Spread neighbours(ResearchMapPlan plan)
    {
        var nearest = new ArrayList<Double>();
        plan.nodes().forEach((id, node) -> nearest.add(plan.nodes().entrySet().stream().filter(other -> !other.getKey().equals(id))
                .mapToDouble(other -> Math.hypot(node.x() - other.getValue().x(), node.y() - other.getValue().y())).min().orElse(0)));
        return Spread.of(nearest);
    }

    /** The sharpest turn between two pieces of one branch, in degrees. */
    static double sharpestTurn(Link link)
    {
        double sharpest = 0;
        for (int i = 1; i < link.xs().length - 1; i++)
        {
            double inX = link.xs()[i] - link.xs()[i - 1];
            double inY = link.ys()[i] - link.ys()[i - 1];
            double outX = link.xs()[i + 1] - link.xs()[i];
            double outY = link.ys()[i + 1] - link.ys()[i];
            if (Math.hypot(inX, inY) < 1e-3 || Math.hypot(outX, outY) < 1e-3)
                continue;
            sharpest = Math.max(sharpest, Math.abs(Math.toDegrees(Math.atan2(inX * outY - inY * outX, inX * outX + inY * outY))));
        }
        return sharpest;
    }

    /**
     * The rules every map must keep, whatever the tree: a broken one is a fault of the layout, never a matter of taste. Each broken rule is named once, with
     * its first case.
     */
    static List<String> hardFaults(ResearchMapPlan plan, Map<Identifier, Research> tree)
    {
        var faults = new ArrayList<String>();
        int node = ResearchMapView.NODE_SIZE;
        var ids = List.copyOf(plan.nodes().keySet());
        overlap:
        for (int a = 0; a < ids.size(); a++)
        {
            for (int b = a + 1; b < ids.size(); b++)
            {
                var first = plan.nodes().get(ids.get(a));
                var second = plan.nodes().get(ids.get(b));
                if (Math.max(Math.abs(first.x() - second.x()), Math.abs(first.y() - second.y())) < node)
                {
                    faults.add("overlap " + ids.get(a).getPath() + " " + ids.get(b).getPath());
                    break overlap;
                }
            }
        }
        var crossings = crossings(plan, tree);
        if (!crossings.isEmpty())
            faults.add("crossing " + crossings.getFirst());
        under:
        for (var link : plan.links())
        {
            if (!isBranch(plan, link))
                continue;
            for (var entry : plan.nodes().entrySet())
            {
                if (entry.getKey().equals(link.child()) || entry.getKey().equals(link.parent()))
                    continue;
                for (int i = 0; i < link.xs().length; i++)
                {
                    if (Math.hypot(link.xs()[i] - entry.getValue().x(), link.ys()[i] - entry.getValue().y()) < node / 2D)
                    {
                        faults.add("under " + link.child().getPath() + " over " + entry.getKey().getPath());
                        break under;
                    }
                }
            }
        }
        for (var link : plan.links())
        {
            if (sharpestTurn(link) >= 12)
            {
                faults.add("corner " + link.child().getPath());
                break;
            }
        }
        for (var id : ids)
        {
            var parent = plan.parentOf(id);
            if (parent != null && plan.reachOf(id) <= plan.reachOf(parent))
            {
                faults.add("inward " + id.getPath());
                break;
            }
        }
        names:
        for (var entry : plan.names().entrySet())
        {
            var label = entry.getValue();
            for (var spot : plan.nodes().values())
            {
                if (label.x() < spot.x() + node / 2 && spot.x() - node / 2 < label.x() + label.width() && label.y() < spot.y() + node / 2
                        && spot.y() - node / 2 < label.y() + label.height())
                {
                    faults.add("name over research " + entry.getKey());
                    break names;
                }
            }
            for (var link : plan.links())
            {
                for (int i = 0; i < link.xs().length; i++)
                {
                    if (link.xs()[i] > label.x() && link.xs()[i] < label.x() + label.width() && link.ys()[i] > label.y() && link.ys()[i] < label.y() + label.height())
                    {
                        faults.add("name over branch " + entry.getKey());
                        break names;
                    }
                }
            }
            for (var other : plan.names().entrySet())
            {
                var second = other.getValue();
                if (other.getKey() != entry.getKey() && label.x() < second.x() + second.width() && second.x() < label.x() + label.width()
                        && label.y() < second.y() + second.height() && second.y() < label.y() + label.height())
                {
                    faults.add("name over name " + entry.getKey() + " " + other.getKey());
                    break names;
                }
            }
        }
        // Laid out with the tests' frame, as every tree measured here is
        var frame = ResearchTrees.frame();
        for (var entry : plan.nodes().entrySet())
        {
            var spot = entry.getValue();
            if (onEye(frame, spot.x() - node / 2D, spot.y() - node / 2D, node, node))
            {
                faults.add("on the eye " + entry.getKey().getPath());
                break;
            }
        }
        for (var entry : plan.names().entrySet())
        {
            var label = entry.getValue();
            if (onEye(frame, label.x(), label.y(), label.width(), label.height()))
            {
                faults.add("name on the eye " + entry.getKey());
                break;
            }
        }
        for (var link : plan.links())
        {
            if (link.parent() != null)
                continue;
            double leaving = Math.atan2(link.ys()[1] - link.ys()[0], link.xs()[1] - link.xs()[0]);
            double outward = Math.atan2(link.ys()[0], link.xs()[0]);
            if (Math.abs(Math.toDegrees(Math.atan2(Math.sin(leaving - outward), Math.cos(leaving - outward)))) >= 10)
            {
                faults.add("askew from the eye " + link.child().getPath());
                break;
            }
        }
        var bounds = plan.bounds();
        boolean outside = plan.nodes().values().stream().anyMatch(spot -> spot.x() - node / 2 < bounds.minX() || spot.x() + node / 2 > bounds.maxX()
                || spot.y() - node / 2 < bounds.minY() || spot.y() + node / 2 > bounds.maxY())
                || plan.names().values().stream().anyMatch(label -> label.x() < bounds.minX() || label.x() + label.width() > bounds.maxX()
                || label.y() < bounds.minY() || label.y() + label.height() > bounds.maxY());
        if (outside)
            faults.add("outside the bounds");
        long requirements = tree.values().stream().mapToLong(research -> research.requires().isEmpty() ? 1 : research.requires().stream().filter(tree::containsKey).count())
                .sum();
        if (!plan.nodes().keySet().equals(tree.keySet()) || plan.links().size() != requirements
                || !plan.names().keySet().equals(tree.values().stream().map(Research::constellation).collect(Collectors.toSet())))
            faults.add("not all drawn");
        return faults;
    }

    /** Whether any point of the box falls inside the eye, which sits at 0, 0. */
    private static boolean onEye(ResearchMapPlan.Frame frame, double x, double y, double width, double height)
    {
        for (double px = x; px <= x + width; px += 1)
        {
            if (insideEye(frame, px, y) || insideEye(frame, px, y + height))
                return true;
        }
        for (double py = y; py <= y + height; py += 1)
        {
            if (insideEye(frame, x, py) || insideEye(frame, x + width, py))
                return true;
        }
        return insideEye(frame, Math.clamp(0, x, x + width), Math.clamp(0, y, y + height));
    }

    private static boolean insideEye(ResearchMapPlan.Frame frame, double x, double y)
    {
        double dx = x / frame.eyeHalfWidth();
        double dy = y / frame.eyeHalfHeight();
        return dx * dx + dy * dy < 1;
    }

    /** How the map looks rather than whether it holds: an even spread and branches near their length. A large odd tree may miss one now and then. */
    static List<String> softFaults(ResearchMapPlan plan)
    {
        var faults = new ArrayList<String>();
        if (plan.nodes().size() < 2)
            return faults;
        var neighbours = neighbours(plan);
        if (neighbours.most() >= neighbours.least() * 1.5)
            faults.add("uneven " + neighbours);
        var branches = branches(plan);
        if (branches.least() <= ResearchMapPlan.REACH * 0.75)
            faults.add("short " + branches);
        var stretches = stretches(plan);
        if (stretches.mean() < ResearchMapPlan.REACH * 0.9 || stretches.mean() > ResearchMapPlan.REACH * 1.2)
            faults.add("stretched " + stretches);
        if (stretches.most() >= ResearchMapPlan.REACH * 2.2)
            faults.add("strung out " + stretches);
        return faults;
    }

    static String report(ResearchMapPlan plan, Map<Identifier, Research> tree)
    {
        var bounds = plan.bounds();
        return String.format("%d researches, %dx%d, %d crossings, branches %s, stretched %s, nearest neighbour %s", tree.size(), bounds.width(), bounds.height(),
                crossings(plan, tree).size(), branches(plan), stretches(plan), neighbours(plan));
    }
}
