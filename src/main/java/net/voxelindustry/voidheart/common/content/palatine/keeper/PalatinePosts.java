package net.voxelindustry.voidheart.common.content.palatine.keeper;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineRandom;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;

/**
 * Where the few keepers left in the palatine halls stand as the halls are written, worked out from the key and the cell's plan alone. Each cell has at
 * most one Pallbearer, on a floor long enough for it to walk. Pure and unit tested.
 */
public final class PalatinePosts
{
    public enum Kind
    {
        PALLBEARER
    }

    /**
     * @param yaw the way it faces, the way its floor runs furthest
     * @param run how far on that way it has room to walk
     */
    public record Post(Kind kind, int x, int y, int z, float yaw, int run)
    {
    }

    private record Key(long key, NodePos node)
    {
    }

    /** How many cells in a thousand hold a Pallbearer, given a floor for one. */
    private static final int  PALLBEARERS = 250;
    private static final long SALT = 0x9A11_BEA2L;
    private static final Set<String> FLOORS = Set.of("floor", "gallery", "processional");
    /** How far in from its cell's edge a post stands, so its plan alone says what is round it. */
    private static final int MARGIN = 20;
    private static final int TRIES  = 12;
    private static final int STEP   = 4;
    private static final int LONGEST_RUN = 48;
    private static final int SHORTEST_RUN = 16;

    private static final Cache<Key, List<Post>> POSTS = CacheBuilder.newBuilder().maximumSize(64).build();

    private PalatinePosts()
    {
    }

    public static List<Post> of(long key, NodePos node)
    {
        try
        {
            return POSTS.get(new Key(key, node), () -> plan(key, node));
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException("Could not post the keepers of the cell at " + node, e.getCause());
        }
    }

    private static List<Post> plan(long key, NodePos node)
    {
        long seed = PalatineRandom.hash(PalatineRandom.hash(key, SALT), ((long) node.i() << 32) ^ (node.j() & 0xFFFFFFFFL));
        if (Math.floorMod(seed, 1000) >= PALLBEARERS)
            return List.of();
        var plan = PalatinePlans.get(key, node);
        var spots = new ArrayList<>(plan.spots.stream().filter(spot -> FLOORS.contains(spot.kindOf()) && inside(node, spot.x(), spot.z(), MARGIN) && !isArrival(key, plan, spot)).toList());
        java.util.Collections.shuffle(spots, new java.util.Random(seed));
        var ground = ground(plan);
        Post best = null;
        for (var spot : spots.subList(0, Math.min(TRIES, spots.size())))
        {
            for (int quarter = 0; quarter < 4; quarter++)
            {
                float yaw = quarter * 90;
                int run = run(ground, node, spot, yaw);
                if (run >= SHORTEST_RUN && (best == null || run > best.run()))
                    best = new Post(Kind.PALLBEARER, spot.x(), spot.y(), spot.z(), yaw, run);
            }
            if (best != null && best.run() >= LONGEST_RUN)
                break;
        }
        return best == null ? List.of() : List.of(best);
    }

    /** How far on it could walk from a spot, or -1 if it couldn't stand there. */
    private static int run(HallGround ground, NodePos node, CellPlan.Spot spot, float yaw)
    {
        int run = -STEP;
        while (run < LONGEST_RUN)
        {
            var at = PallbearerGait.place(spot.x() + 0.5, spot.z() + 0.5, yaw, run + STEP, 0);
            if (!inside(node, (int) Math.floor(at[0]), (int) Math.floor(at[1]), MARGIN) || !PallbearerBody.fits(ground, at[0], spot.y(), at[1], yaw))
                break;
            run += STEP;
        }
        return run;
    }

    private static boolean inside(NodePos node, int x, int z, int margin)
    {
        return x >= node.minX() + margin && x <= node.maxX() - margin && z >= node.minZ() + margin && z <= node.maxZ() - margin;
    }

    /** Whether a spot lies in the hall newcomers enter by, which none keeps. */
    private static boolean isArrival(long key, CellPlan plan, CellPlan.Spot spot)
    {
        return plan.spaces.stream().anyMatch(space -> space.holds(spot.x(), spot.z()) && spot.y() >= space.y0() && spot.y() <= space.y1() && VoidPalatine.isThreshold(key, space));
    }

    /** A cell's plan as a keeper's feet know it. */
    static HallGround ground(CellPlan plan)
    {
        return (x, y, z) -> plan.materialAt(x, y, z) != PalatineMaterial.AIR;
    }
}
