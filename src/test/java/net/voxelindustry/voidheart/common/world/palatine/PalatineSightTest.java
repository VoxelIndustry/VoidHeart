package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the brief's words against the halls from where a player stands: the gaze runs far, other floors are in sight, what is seen takes a long way round to reach, and the space is enclosed but loosely.
 */
class PalatineSightTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L, 4242L };
    private static final int CELLS = 8;
    /** Fewer of the rarest kind, each far from the next, so the survey holds no more of the halls at once. */
    private static final int RARE_CELLS = 3;
    private static final int SPOTS_PER_KIND = 3;
    private static final int AZIMUTHS = 24;
    private static final int LOW_ELEVATION = 15;
    private static final int ELEVATION_STEP = 3;
    private static final int MAX_ELEVATION = 60;
    /** Where a player stops to look out, rather than walks through. */
    private static final java.util.Set<String> LOOKOUTS = java.util.Set.of("arcade", "mouth", "terrace", "crossing", "bridge", "landing", "deck", "tier", "seat");
    private static final double REACH = 320;
    private static final double EYE = 1.62;
    private static final int NEAR = 32;

    private static final DoubleArrayList LONGEST = new DoubleArrayList();
    private static final DoubleArrayList LEVELS = new DoubleArrayList();
    private static final DoubleArrayList DETOURS = new DoubleArrayList();
    private static final java.util.Map<String, DoubleArrayList> BY_KIND = new java.util.TreeMap<>();
    private static int nearRays;
    private static int lowRays;

    @BeforeAll
    static void survey()
    {
        var random = new Random(3);
        for (long seed : SEEDS)
        {
            for (var kind : NodeKind.values())
            {
                // A region of its own for each kind, so what one painted is let go before the next: Audiences lie far apart
                var region = new PalatineRegion(seed);
                for (var node : nodes(kind))
                {
                    var spots = new ArrayList<>(PalatinePlans.get(seed, node).spots);
                    java.util.Collections.shuffle(spots, random);
                    var chosen = new ArrayList<CellPlan.Spot>();
                    var counts = new java.util.HashMap<String, Integer>();
                    for (var spot : spots)
                    {
                        if (counts.merge(spot.kindOf(), 1, Integer::sum) <= SPOTS_PER_KIND)
                            chosen.add(spot);
                    }
                    var walked = chosen.stream().filter(spot -> LOOKOUTS.contains(spot.kindOf())).findFirst().orElse(chosen.getFirst());
                    var walker = new PalatineWalker(region, node.minX() - Palatine.PITCH, node.minZ() - Palatine.PITCH, node.maxX() + Palatine.PITCH, node.maxZ() + Palatine.PITCH).walkFrom(walked.x(), walked.y(), walked.z());
                    for (var spot : chosen)
                        look(region, spot, spot == walked ? walker : null);
                }
            }
        }
        System.out.printf("Sight: median longest %.0f, median levels in sight from lookouts %.1f (%.0f%% see 3 or more), median detour %.2f over %d sightings, %.0f%% of level sight lines blocked within %d%n",
                median(LONGEST), median(LEVELS), share(LEVELS, 3) * 100, median(DETOURS), DETOURS.size(), 100.0 * nearRays / lowRays, NEAR);
        BY_KIND.forEach((kind, levels) -> System.out.printf("  %s: %d spots, median %.1f levels, %.0f%% see 3 or more%n", kind, levels.size(), median(levels), share(levels, 3) * 100));
    }

    private static List<NodePos> nodes(NodeKind kind)
    {
        var nodes = new ArrayList<NodePos>();
        int count = kind == NodeKind.AUDIENCE ? RARE_CELLS : CELLS;
        for (int i = 0; nodes.size() < count; i++)
        {
            var node = new NodePos(i % 5 - 2, i / 5 + 4);
            if (NodeKind.at(node) == kind)
                nodes.add(node);
        }
        return nodes;
    }

    private static void look(PalatineRegion region, CellPlan.Spot spot, PalatineWalker walker)
    {
        double ox = spot.x() + 0.5;
        double oy = spot.y() + EYE;
        double oz = spot.z() + 0.5;
        double longest = 0;
        var storeys = new IntOpenHashSet();
        for (int azimuth = 0; azimuth < AZIMUTHS; azimuth++)
        {
            double yaw = Math.PI * 2 * azimuth / AZIMUTHS;
            for (int elevation = -MAX_ELEVATION; elevation <= MAX_ELEVATION; elevation += ELEVATION_STEP)
            {
                double pitch = Math.toRadians(elevation);
                double dx = Math.cos(yaw) * Math.cos(pitch);
                double dz = Math.sin(yaw) * Math.cos(pitch);
                double dy = Math.sin(pitch);
                var hit = PalatineRays.cast(region, ox, oy, oz, dx, dy, dz, REACH);
                if (Math.abs(elevation) <= LOW_ELEVATION)
                {
                    longest = Math.max(longest, hit.distance());
                    lowRays++;
                    if (!hit.missed() && hit.distance() < NEAR)
                        nearRays++;
                }
                if (hit.missed() || !isWalkway(hit.material()))
                    continue;
                int top = hit.y();
                while (isWalkway(region.get(hit.x(), top + 1, hit.z())))
                    top++;
                int feet = top + 1;
                if (!region.canStand(hit.x(), feet, hit.z()) || Math.abs(feet - spot.y()) < 8)
                    continue;
                storeys.add(Math.floorDiv(feet + Palatine.STOREY / 2, Palatine.STOREY));
                if (walker != null)
                {
                    int steps = walker.steps(hit.x(), feet, hit.z());
                    double straight = Math.sqrt(sq(hit.x() - spot.x()) + sq(feet - spot.y()) + sq(hit.z() - spot.z()));
                    if (steps > 0)
                        DETOURS.add(steps / straight);
                }
            }
        }
        LONGEST.add(longest);
        if (LOOKOUTS.contains(spot.kindOf()))
        {
            LEVELS.add(storeys.size());
            BY_KIND.computeIfAbsent(spot.kindOf(), kind -> new DoubleArrayList()).add(storeys.size());
        }
    }

    /** The slab of a floor laid to be walked, seen from above or edge on, rather than the roof of a gallery or the top of a step built for the court. */
    private static boolean isWalkway(PalatineMaterial material)
    {
        return material == PalatineMaterial.DECK || material.isStair();
    }

    private static double sq(double value)
    {
        return value * value;
    }

    private static double median(DoubleArrayList values)
    {
        var sorted = values.toDoubleArray();
        java.util.Arrays.sort(sorted);
        return sorted.length == 0 ? 0 : sorted[sorted.length / 2];
    }

    private static double share(DoubleArrayList values, double atLeast)
    {
        int count = 0;
        for (double value : values)
        {
            if (value >= atLeast)
                count++;
        }
        return values.isEmpty() ? 0 : (double) count / values.size();
    }

    @Test
    void theGazeRunsFar()
    {
        assertTrue(median(LONGEST) >= 160, "median longest sight " + median(LONGEST));
    }

    @Test
    void floorsUponFloorsAreInSight()
    {
        assertTrue(share(LEVELS, 3) >= 0.5, "share seeing three other levels " + share(LEVELS, 3));
    }

    @Test
    void whatIsSeenTakesTheLongWayRound()
    {
        assertTrue(DETOURS.size() >= 20, "too few sightings reached " + DETOURS.size());
        assertTrue(median(DETOURS) >= 2, "median detour " + median(DETOURS));
    }

    @Test
    void theSpaceIsLooselyEnclosed()
    {
        double share = (double) nearRays / lowRays;
        assertTrue(share >= 0.4 && share <= 0.7, "share of level sight blocked near " + share);
    }
}
