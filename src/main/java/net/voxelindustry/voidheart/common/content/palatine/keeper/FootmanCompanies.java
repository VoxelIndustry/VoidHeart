package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Where a company of Footmen stands in a cell, if one does: two files facing one another across a way people go, so that whoever goes on passes between them.
 * One in the processional is twice as long, and stands wider. Pure and unit tested with the rest of the posts.
 */
final class FootmanCompanies
{
    /** How many cells in a thousand hold a company, given room for one. */
    private static final int  COMPANIES = 550;
    private static final long SALT = 0xF007_3E4L;
    private static final Set<String> WAYS = Set.of("gallery", "scala", "bridge", "ring", "tier", "loft", "floor", "hall", "court", "well", "pan", "terrace", "way");
    private static final String PROCESSIONAL = "processional";
    /** How many stand in a file, and in one along the processional. */
    private static final int LEAST = 4, MOST = 6, LONG_LEAST = 8, LONG_MOST = 12;
    /** From one of a file to the next, and how far off the middle of the way each file stands, the widest that fits taken. */
    private static final int   PITCH = 2;
    private static final int[] HALVES = { 3, 2 }, LONG_HALVES = { 8 };
    private static final int   CLEAR = 3;
    /** How far apart places are tried down a processional. */
    private static final int   SITE = 24;
    private static final double FROM_PALLBEARER = 24;

    private FootmanCompanies()
    {
    }

    static List<PalatinePosts.Post> of(long key, NodePos node, List<PalatinePosts.Post> taken)
    {
        long seed = PalatinePosts.seed(key, node, SALT);
        if (Math.floorMod(seed, 1000) >= COMPANIES)
            return List.of();
        var plan = PalatinePlans.get(key, node);
        var ground = PalatinePosts.ground(plan);
        var random = new Random(seed);
        // A processional's own first, where one runs through the cell
        var spots = new ArrayList<>(processional(plan));
        var others = new ArrayList<>(plan.spots.stream().filter(spot -> WAYS.contains(spot.kindOf())).toList());
        Collections.shuffle(spots, random);
        Collections.shuffle(others, random);
        spots.addAll(others);
        spots.removeIf(spot -> !PalatinePosts.inside(node, spot.x(), spot.z(), PalatinePosts.MARGIN) || PalatinePosts.isArrival(key, plan, spot.x(), spot.y(), spot.z()) || !isFree(spot, taken));
        int files = LEAST + random.nextInt(MOST - LEAST + 1), longFiles = LONG_LEAST + random.nextInt(LONG_MOST - LONG_LEAST + 1);
        for (var spot : spots)
        {
            boolean processional = spot.kindOf().equals(PROCESSIONAL);
            for (int half : processional ? LONG_HALVES : HALVES)
            {
                // Down a processional's length, anywhere else whichever way has the more room
                var alongX = processional && !runsAlongX(plan, spot) ? List.<PalatinePosts.Post>of() : company(ground, node, spot, true, half, processional ? longFiles : files);
                var alongZ = processional && runsAlongX(plan, spot) ? List.<PalatinePosts.Post>of() : company(ground, node, spot, false, half, processional ? longFiles : files);
                var best = alongX.size() >= alongZ.size() ? alongX : alongZ;
                if (best.size() >= 2 * (processional ? LONG_LEAST : LEAST))
                    return best;
            }
        }
        return List.of();
    }

    /** Places down the middle of a processional, which its plan names only one of. */
    private static List<CellPlan.Spot> processional(CellPlan plan)
    {
        var spots = new ArrayList<CellPlan.Spot>();
        for (var space : plan.spaces)
        {
            if (space.kind() != PalatineVolumes.Kind.PROCESSIONAL)
                continue;
            boolean alongX = runsAlongX(space);
            int from = alongX ? Math.max(space.x0(), plan.node.minX()) : Math.max(space.z0(), plan.node.minZ());
            int to = alongX ? Math.min(space.x1(), plan.node.maxX()) : Math.min(space.z1(), plan.node.maxZ());
            for (int along = from + PalatinePosts.MARGIN; along <= to - PalatinePosts.MARGIN; along += SITE)
                spots.add(new CellPlan.Spot(alongX ? along : space.centreX(), space.y0(), alongX ? space.centreZ() : along, PROCESSIONAL));
        }
        return spots;
    }

    private static boolean runsAlongX(PalatineVolumes.Volume space)
    {
        return space.x1() - space.x0() > space.z1() - space.z0();
    }

    private static boolean runsAlongX(CellPlan plan, CellPlan.Spot spot)
    {
        return plan.spaces.stream().anyMatch(space -> space.kind() == PalatineVolumes.Kind.PROCESSIONAL && space.holds(spot.x(), spot.z()) && space.y0() == spot.y() && runsAlongX(space));
    }

    private static boolean isFree(CellPlan.Spot spot, List<PalatinePosts.Post> taken)
    {
        return taken.stream().noneMatch(post -> post.kind() == PalatinePosts.Kind.PALLBEARER && Math.abs(post.y() - spot.y()) < Palatine.STOREY
                && Math.hypot(post.x() - spot.x(), post.z() - spot.z()) < FROM_PALLBEARER);
    }

    /** As many pairs as stand on from the spot, either way along, before one of them or the middle between them has no ground. */
    private static List<PalatinePosts.Post> company(HallGround ground, NodePos node, CellPlan.Spot spot, boolean alongX, int half, int files)
    {
        int back = 0, on = 0;
        while (back + on + 1 < files && pairStands(ground, node, spot, alongX, half, -(back + 1) * PITCH))
            back++;
        while (back + on + 1 < files && pairStands(ground, node, spot, alongX, half, (on + 1) * PITCH))
            on++;
        // Evenly about the spot where there is room both ways
        while (back > on + 1 && pairStands(ground, node, spot, alongX, half, (on + 1) * PITCH))
        {
            back--;
            on++;
        }
        var posts = new ArrayList<PalatinePosts.Post>();
        if (!pairStands(ground, node, spot, alongX, half, 0))
            return posts;
        for (int n = -back; n <= on; n++)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                int along = n * PITCH, across = side * half;
                float yaw = alongX ? side > 0 ? 180 : 0 : side > 0 ? 90 : -90;
                posts.add(new PalatinePosts.Post(PalatinePosts.Kind.FOOTMAN, spot.x() + (alongX ? along : across), spot.y(), spot.z() + (alongX ? across : along), yaw, posts.isEmpty() ? half : 0));
            }
        }
        return posts;
    }

    private static boolean pairStands(HallGround ground, NodePos node, CellPlan.Spot spot, boolean alongX, int half, int along)
    {
        // The whole of the way between the two, so that neither stands past a wall or a drop from the other
        for (int across = -half; across <= half; across++)
            for (int step = along - 1; step <= along; step++)
                if (!stands(ground, node, spot.x() + (alongX ? step : across), spot.y(), spot.z() + (alongX ? across : step)))
                    return false;
        return true;
    }

    private static boolean stands(HallGround ground, NodePos node, int x, int y, int z)
    {
        if (!PalatinePosts.inside(node, x, z, 0) || !ground.solid(x, y - 1, z))
            return false;
        for (int up = 0; up < CLEAR; up++)
            if (ground.solid(x, y + up, z))
                return false;
        return true;
    }
}
