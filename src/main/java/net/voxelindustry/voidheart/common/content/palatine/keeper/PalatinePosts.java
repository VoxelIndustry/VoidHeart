package net.voxelindustry.voidheart.common.content.palatine.keeper;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineRandom;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutionException;

/**
 * Where the few keepers left in the palatine halls stand as the halls are written, worked out from the key and the cell's plan alone. Each cell has at
 * most one Pallbearer, on a floor long enough for it to walk, one Verger, on a pier with a way over to another, and one roost of Nightjars, in a row under a
 * vault high over a floor; and two Gisants stand in for two of the figures along one wall of a sleepers' court, and for those beside a sealed door; and one Handmaiden in a
 * wall. A company of Footmen keeps a way in about half of them ({@link FootmanCompanies}). Pure and unit tested.
 */
public final class PalatinePosts
{
    public enum Kind
    {
        PALLBEARER, VERGER, NIGHTJAR, GISANT, HANDMAIDEN, FOOTMAN
    }

    /**
     * @param yaw the way a Pallbearer faces, the way its floor runs furthest, the way a Nightjar's back is turned, or the way a Gisant's figure faces, which
     *            stands at the post, or the way the wall a Handmaiden is in faces, whose block is at the post,
     *            or the way a Footman faces
     * @param run how far on that way it has room to walk, how many piers a Verger has a way over to, or how high over the floor the middle one of a roost
     *            hangs, 0 for the others, 1 for the first of two Gisants and 0 for the second, which follows it, or how high over the floor a Handmaiden's block is, or how
     *            far before the first of a company the middle between its files lies, 0 for the rest of it, and -1 for one held off by a disruption field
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
    /** How many in a thousand hold a Verger, given a pier for one. */
    private static final int  VERGERS = 350;
    private static final long VERGER_SALT = 0x7E26_E211L;
    /** How far a Verger's pier keeps from a Pallbearer's post on the same storey. */
    private static final double APART = 40;
    private static final Set<String> FLOORS = Set.of("floor", "gallery", "processional");
    /** How many in a thousand hold a roost of Nightjars, given a vault for one, how far apart they hang and how high over the floor at least. */
    private static final int  ROOSTS = 500;
    private static final long ROOST_SALT = 0x4167_47A2L;
    private static final int  ROOST_APART = 11;
    private static final int  ROOST_HIGH = 28, VAULT_REACH = 160;
    /** How much higher or lower the vault may be over one of a roost than over the next. */
    private static final int  VAULT_STEP = 6;
    /** How many sealed doors in a thousand, and cells of sleepers' courts, two Gisants stand in, and how far apart those of a court do. */
    private static final int  DOOR_GUARDS = 500, COURT_GUARDS = 650;
    private static final long GUARD_SALT = 0x6154_4E75L;
    private static final int  GUARD_NEAR = 8, GUARD_FAR = 40;
    /** How many cells in a thousand hold a Handmaiden, how much of the wall it is in is whole, and how far off a wall is looked for. */
    private static final int    HANDMAIDENS = 400;
    private static final long   MAIDEN_SALT = 0x4861_6E64L;
    private static final double WHOLE_WALL = 0.95, WALL_FAR = 24;
    /** How far in from its cell's edge a post stands, so its plan alone says what is round it. */
    static final int MARGIN = 20;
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
        var posts = new ArrayList<>(pallbearer(key, node));
        var verger = verger(key, node, posts);
        if (verger != null)
            posts.add(verger);
        posts.addAll(roost(key, node));
        posts.addAll(guards(key, node));
        var handmaiden = handmaiden(key, node);
        if (handmaiden != null)
            posts.add(handmaiden);
        // None keeps an office where a disruption field bars it, so a cell's Footmen are placed for those left
        HeldOff.leaveOut(key, node, posts);
        var company = new ArrayList<>(FootmanCompanies.of(key, node, posts));
        HeldOff.leaveOut(key, node, company);
        posts.addAll(company);
        posts.addAll(HeldOff.watch(key, node));
        return List.copyOf(posts);
    }

    static long seed(long key, NodePos node, long salt)
    {
        return PalatineRandom.hash(PalatineRandom.hash(key, salt), ((long) node.i() << 32) ^ (node.j() & 0xFFFFFFFFL));
    }

    /** In a whole stretch of wall over a floor. */
    private static @Nullable Post handmaiden(long key, NodePos node)
    {
        long seed = seed(key, node, MAIDEN_SALT);
        if (Math.floorMod(seed, 1000) >= HANDMAIDENS)
            return null;
        var plan = PalatinePlans.get(key, node);
        var ground = ground(plan);
        var spots = new ArrayList<>(plan.spots.stream().filter(spot -> inside(node, spot.x(), spot.z(), MARGIN + (int) WALL_FAR) && !isArrival(key, plan, spot.x(), spot.y(), spot.z())).toList());
        Collections.shuffle(spots, new Random(seed));
        for (var spot : spots)
        {
            var seat = HandmaidenSeat.near(ground, new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5), WALL_FAR);
            if (seat != null && seat.isWall() && seat.block().getY() == spot.y() + HandmaidenSeat.HIGH && seat.room(ground) >= WHOLE_WALL && seat.inReach(ground))
                return new Post(Kind.HANDMAIDEN, seat.block().getX(), seat.block().getY(), seat.block().getZ(), seat.face().toYRot(), HandmaidenSeat.HIGH);
        }
        return null;
    }

    /** The figures beside about half the sealed doors, and two in one wall of a sleepers' court. */
    private static List<Post> guards(long key, NodePos node)
    {
        var plan = PalatinePlans.get(key, node);
        var posts = new ArrayList<Post>();
        // Only ones that stand whole, nothing written over any of them
        var sleepers = plan.sleepers.stream().filter(sleeper -> inside(node, sleeper.x(), sleeper.z(), Sleeper.DEEP)
                && sleeper.all(cell -> plan.materialAt(cell[0], cell[1], cell[2]) == PalatineMaterial.METAL)).toList();
        long seed = seed(key, node, GUARD_SALT);
        var random = new java.util.Random(seed);
        for (var first : sleepers)
        {
            if (!first.door())
                continue;
            for (var second : sleepers)
            {
                // The two beside one wicket, the first the lower along the wall
                int along = (second.x() - first.x()) + (second.z() - first.z());
                if (second.door() && second.y() == first.y() && second.yaw() == first.yaw() && along > 0 && along < GUARD_NEAR && first.distance(second.middleX(), second.y(), second.middleZ()) < GUARD_NEAR
                        && Math.floorMod(PalatineRandom.hash(key, GUARD_SALT, first.x(), first.y(), first.z()), 1000) < DOOR_GUARDS)
                    pair(posts, first, second);
            }
        }
        var court = new ArrayList<>(sleepers.stream().filter(sleeper -> !sleeper.door()).toList());
        if (court.isEmpty() || random.nextInt(1000) >= COURT_GUARDS)
            return posts;
        java.util.Collections.shuffle(court, random);
        for (var first : court)
        {
            for (var second : court)
            {
                double apart = first.distance(second.middleX(), second.y(), second.middleZ());
                if (second.y() == first.y() && second.yaw() == first.yaw() && apart > GUARD_NEAR && apart < GUARD_FAR && (first.dx() != 0 ? second.x() == first.x() : second.z() == first.z()))
                {
                    pair(posts, first, second);
                    return posts;
                }
            }
        }
        return posts;
    }

    private static void pair(List<Post> posts, Sleeper first, Sleeper second)
    {
        posts.add(new Post(Kind.GISANT, first.x(), first.y(), first.z(), first.yaw(), 1));
        posts.add(new Post(Kind.GISANT, second.x(), second.y(), second.z(), second.yaw(), 0));
    }

    private static List<Post> roost(long key, NodePos node)
    {
        long seed = seed(key, node, ROOST_SALT);
        if (Math.floorMod(seed, 1000) >= ROOSTS)
            return List.of();
        var plan = PalatinePlans.get(key, node);
        var ground = ground(plan);
        int margin = MARGIN + ROOST_APART;
        var spots = new ArrayList<>(plan.spots.stream().filter(spot -> inside(node, spot.x(), spot.z(), margin) && !isArrival(key, plan, spot.x(), spot.y(), spot.z())).toList());
        Collections.shuffle(spots, new Random(seed));
        for (var spot : spots)
        {
            int vault = NightjarRoost.vaultOver(ground, spot.x(), spot.y(), spot.z(), VAULT_REACH);
            if (vault < spot.y() + ROOST_HIGH || !NightjarRoost.holds(ground, spot.x(), vault, spot.z()))
                continue;
            for (int quarter = 0; quarter < 2; quarter++)
            {
                var posts = new ArrayList<Post>();
                posts.add(new Post(Kind.NIGHTJAR, spot.x(), vault - NightjarBalance.HANG, spot.z(), quarter * 90, vault - NightjarBalance.HANG - spot.y()));
                for (int side = -1; side <= 1; side += 2)
                {
                    int x = spot.x() + (quarter == 0 ? side * ROOST_APART : 0), z = spot.z() + (quarter == 0 ? 0 : side * ROOST_APART);
                    int over = NightjarRoost.vaultOver(ground, x, vault - VAULT_STEP, z, VAULT_STEP * 2);
                    if (over != Integer.MIN_VALUE && NightjarRoost.holds(ground, x, over, z))
                        posts.add(new Post(Kind.NIGHTJAR, x, over - NightjarBalance.HANG, z, quarter * 90, 0));
                }
                if (posts.size() == NightjarBalance.ROOST)
                    return posts;
            }
        }
        return List.of();
    }

    private static @Nullable Post verger(long key, NodePos node, List<Post> taken)
    {
        long seed = seed(key, node, VERGER_SALT);
        if (Math.floorMod(seed, 1000) >= VERGERS)
            return null;
        var plan = PalatinePlans.get(key, node);
        var ground = ground(plan);
        var piers = new ArrayList<Pier>();
        int grid = Palatine.DECK_PIER_GRID;
        for (int x = Math.ceilDiv(node.minX() + MARGIN, grid) * grid; x <= node.maxX() - MARGIN; x += grid)
        {
            for (int z = Math.ceilDiv(node.minZ() + MARGIN, grid) * grid; z <= node.maxZ() - MARGIN; z += grid)
            {
                for (int y = Math.ceilDiv(Palatine.MIN_Y, Palatine.STOREY) * Palatine.STOREY; y < Palatine.MIN_Y + Palatine.HEIGHT; y += Palatine.STOREY)
                {
                    var pier = Pier.at(ground, x, z, y);
                    // One it can be walked up to, on the floor it stands on
                    if (pier != null && pier.base() == y && pier.onFloor(ground) && !isArrival(key, plan, x, y, z)
                            && taken.stream().noneMatch(post -> Math.abs(post.y() - pier.base()) < Palatine.STOREY && pier.distance(post.x(), post.z()) < APART))
                        piers.add(pier);
                }
            }
        }
        java.util.Collections.shuffle(piers, new java.util.Random(seed));
        for (var pier : piers)
        {
            int ways = 0;
            for (var side : Pier.SIDES)
            {
                int x = pier.x() + side[0] * grid, z = pier.z() + side[1] * grid;
                var to = inside(node, x, z, MARGIN) ? Pier.at(ground, x, z, pier.base()) : null;
                if (to != null && pier.levelWith(to) && PierCrossing.find(ground, pier.track(), 0, to.track(), to.base() + VergerBalance.BAR_HEIGHT) != null)
                    ways++;
            }
            if (ways > 0)
                return new Post(Kind.VERGER, pier.x(), pier.base(), pier.z(), 0, ways);
        }
        return null;
    }

    private static List<Post> pallbearer(long key, NodePos node)
    {
        long seed = seed(key, node, SALT);
        if (Math.floorMod(seed, 1000) >= PALLBEARERS)
            return List.of();
        var plan = PalatinePlans.get(key, node);
        var spots = new ArrayList<>(plan.spots.stream().filter(spot -> FLOORS.contains(spot.kindOf()) && inside(node, spot.x(), spot.z(), MARGIN) && !isArrival(key, plan, spot.x(), spot.y(), spot.z())).toList());
        Collections.shuffle(spots, new Random(seed));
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

    static boolean inside(NodePos node, int x, int z, int margin)
    {
        return x >= node.minX() + margin && x <= node.maxX() - margin && z >= node.minZ() + margin && z <= node.maxZ() - margin;
    }

    /** Whether a place lies in the hall newcomers enter by, which none keeps. */
    static boolean isArrival(long key, CellPlan plan, int x, int y, int z)
    {
        return plan.spaces.stream().anyMatch(space -> space.holds(x, z) && y >= space.y0() && y <= space.y1() && VoidPalatine.isThreshold(key, space));
    }

    /** A cell's plan as a keeper's feet know it. */
    static HallGround ground(CellPlan plan)
    {
        return (x, y, z) -> plan.materialAt(x, y, z) != PalatineMaterial.AIR;
    }
}
