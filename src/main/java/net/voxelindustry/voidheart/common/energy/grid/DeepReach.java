package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where Deep azurium's fields reach through open portal-frame pairs. A Deep pylon's field holding a portal's core continues out of its partner, with
 * what is left of its radius past that core, so machines on the far side draw from the grid at home. Only portal frames carry it, never the armillary's
 * rifts.
 * <p>
 * Each grid lists the reaches its Deep pylons make when it rebuilds, and a far-side draw is taken at the near core, which lies inside the Deep field.
 * A reach also feeds the far side's grid: every pylon whose bundle it holds is handed what is drawn at the near core, as a Reverse Field Fold's feed
 * is, so the far grid's pylons carry it on, and through a Deep pylon of theirs on out of another portal. Every portal pair has one end in a pocket,
 * so this is how a grid at home reaches a base through the pocket. A machine whose draw already comes through such a feed doesn't also draw through
 * the reach, which would count the same energy twice.
 */
public final class DeepReach
{
    /** Reaches not rebuilt this long ago belong to a grid that is gone. */
    private static final int STALE_TICKS = 200;

    /**
     * @param bundle     the Deep bundle whose field reaches through
     * @param nearCore   the portal core inside that field, where far draws are taken
     * @param nearMiddle the middle of the near portal, where the thread runs to
     * @param farCore    the partner core, which the reach is centered on
     * @param radius     what is left of the field past the far core
     */
    public record Reach(ResourceKey<Level> nearLevel, BlockPos bundle, BlockPos nearCore, Vec3 nearMiddle, ResourceKey<Level> farLevel, BlockPos farCore,
                        double radius, long builtAt)
    {
        public boolean covers(BlockPos pos)
        {
            return farCore.distSqr(pos) <= radius * radius;
        }
    }

    private static final Map<ResourceKey<Level>, List<Reach>> BY_NEAR = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Reach>> BY_FAR  = new HashMap<>();

    private DeepReach()
    {
    }

    /**
     * Names a reach's feed from tick to tick: reaches out of one near core draw on one pool, so they feed as one.
     */
    record FeedKey(ResourceKey<Level> nearLevel, BlockPos nearCore)
    {
        static FeedKey of(Reach reach)
        {
            return new FeedKey(reach.nearLevel(), reach.nearCore());
        }
    }

    /**
     * Every pylon of a level's grid joined by arcs to those each feed into it hands to, which the feed's energy can be routed to, in the layout they
     * were numbered by, so draws can tell which reaches already come through the grid.
     */
    private record Fed(GridLayout layout, Map<FeedKey, java.util.BitSet> served, Map<BlockPos, java.util.Set<Object>> barred)
    {
        boolean serves(FeedKey key, BlockPos pos)
        {
            var reached = served.get(key);
            if (reached == null)
                return false;
            for (int pylon : layout.covering(pos))
                if (reached.get(pylon))
                    return true;
            return false;
        }
    }

    private static final Map<ResourceKey<Level>, Fed> FED = new HashMap<>();

    /**
     * The reaches a Deep pylon's field makes through the portal cores it holds, open ones only.
     */
    static List<Reach> through(ServerLevel level, BlockPos bundle, int radius)
    {
        var reaches = new ArrayList<Reach>();
        for (int chunkX = (bundle.getX() - radius) >> 4; chunkX <= (bundle.getX() + radius) >> 4; chunkX++)
        {
            for (int chunkZ = (bundle.getZ() - radius) >> 4; chunkZ <= (bundle.getZ() + radius) >> 4; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (!(entity instanceof PortalFrameCoreTile core) || core.getLink() == null || core.isBroken() || core.isDark())
                        continue;
                    double left = radius - Math.sqrt(bundle.distSqr(core.getBlockPos()));
                    if (left <= 0)
                        continue;
                    var link = core.getLink();
                    reaches.add(new Reach(level.dimension(), bundle.immutable(), core.getBlockPos().immutable(), core.getPortalMiddlePos(true),
                            link.world(), link.pos().immutable(), left, level.getServer().getTickCount()));
                }
            }
        }
        return reaches;
    }

    /**
     * The feeds the reaches coming out into this level make into its grid, their pylons numbered by its current layout. Each draws at its near core,
     * from that level's fields only, which a failed reactor's dead zone there cuts off as it cuts any draw.
     */
    public static List<VoidGridLedger.Feed> feedsInto(ServerLevel level, VoidGridLedger ledger)
    {
        var reaches = into(level);
        if (reaches.isEmpty())
        {
            FED.remove(level.dimension());
            return List.of();
        }
        var layout = ledger.layout();
        var byKey = new java.util.LinkedHashMap<FeedKey, List<Reach>>();
        for (var reach : reaches)
        {
            // A failed reactor's dead zone cuts the field where it comes out, as it cuts every draw there
            if (!ReactorScars.inDeadZone(level, reach.farCore()))
                byKey.computeIfAbsent(FeedKey.of(reach), key -> new ArrayList<>()).add(reach);
        }

        var feeds = new ArrayList<VoidGridLedger.Feed>();
        var served = new HashMap<FeedKey, java.util.BitSet>();
        var barred = new HashMap<BlockPos, java.util.Set<Object>>();
        for (var entry : byKey.entrySet())
        {
            var key = entry.getKey();
            var near = level.getServer().getLevel(key.nearLevel());
            if (near == null)
                continue;
            // A reach coming out into the grid it draws from would only pass what it drew round again through the pylons joined to its own
            var leftOut = key.nearLevel().equals(level.dimension()) ? ledger.joinedByArcs(key.nearCore()) : new java.util.BitSet();
            leftOut.or(loopingBack(level, ledger, key, near));
            int[] pylons = fedPylons(layout, entry.getValue(), leftOut);
            if (pylons.length == 0)
                continue;
            served.put(key, ledger.joinedByArcs(pylons));
            feeds.add(new VoidGridLedger.Feed(key, pylons, amount -> VoidEnergy.drawHere(near, key.nearCore(), amount)));
            // What came in through a portal never goes back out through it, nor to a machine drawing through it from the other side
            for (var reach : entry.getValue())
                barred.computeIfAbsent(reach.farCore(), pos -> new java.util.HashSet<>()).add(key);
        }
        FED.put(level.dimension(), new Fed(layout, Map.copyOf(served), Map.copyOf(barred)));
        return feeds;
    }

    /**
     * The pylons of this level's grid a reach coming back from its near level would only hand round again: where the near core draws on a feed that
     * itself came from this level, the pylons joined by arcs to where that feed draws here. A field going home through one portal and back through
     * another passes nothing new.
     */
    private static java.util.BitSet loopingBack(ServerLevel level, VoidGridLedger ledger, FeedKey key, ServerLevel near)
    {
        var looping = new java.util.BitSet();
        var nearFed = FED.get(key.nearLevel());
        var nearGrid = VoidGrid.get(near);
        if (nearFed == null || nearGrid == null || nearFed.layout() != nearGrid.layout())
            return looping;
        var skip = nearFed.barred().getOrDefault(key.nearCore(), java.util.Set.of());
        for (var back : nearFed.served().keySet())
        {
            if (back.nearLevel().equals(level.dimension()) && !skip.contains(back) && nearFed.serves(back, key.nearCore()))
                looping.or(ledger.joinedByArcs(back.nearCore()));
        }
        return looping;
    }

    /**
     * The portal cores of this level whose draws never take from the feed that came in through them, as the last {@link #feedsInto} found them.
     */
    public static Map<BlockPos, java.util.Set<Object>> barredIn(ServerLevel level)
    {
        var fed = FED.get(level.dimension());
        return fed == null ? Map.of() : fed.barred();
    }

    /**
     * The pylons whose bundles any of the reaches holds, less those left out. Pure, so it is unit tested.
     */
    static int[] fedPylons(GridLayout layout, List<Reach> reaches, java.util.BitSet leftOut)
    {
        var pylons = layout.pylons();
        var found = new int[pylons.size()];
        int count = 0;
        for (int i = 0; i < pylons.size(); i++)
        {
            if (leftOut.get(i))
                continue;
            for (var reach : reaches)
            {
                if (reach.covers(pylons.get(i).bundle()))
                {
                    found[count++] = i;
                    break;
                }
            }
        }
        return java.util.Arrays.copyOf(found, count);
    }

    /**
     * Whether a draw at pos takes from this reach directly: it covers pos, and pos isn't served by the far grid's feed from the same near core.
     */
    private static boolean direct(ServerLevel level, Reach reach, BlockPos pos)
    {
        if (!reach.covers(pos))
            return false;
        var fed = fedNow(level);
        return fed == null || !fed.serves(FeedKey.of(reach), pos);
    }

    /**
     * What the last {@link #feedsInto} found for this level, while its grid's layout is still the one it numbered pylons by.
     */
    private static @org.jspecify.annotations.Nullable Fed fedNow(ServerLevel level)
    {
        var fed = FED.get(level.dimension());
        var grid = VoidGrid.get(level);
        return fed == null || grid == null || fed.layout() != grid.layout() ? null : fed;
    }

    /**
     * Adds what the feeds serving a draw at pos take from where they draw: each near core, what a draw there takes from at home, and on through the
     * feeds serving that, so a draw fed through the pocket still meets the draws at home it competes with.
     */
    private static void addFeedNames(ServerLevel level, BlockPos pos, java.util.Set<Object> names, java.util.Set<Object> visited)
    {
        var fed = fedNow(level);
        if (fed == null)
            return;
        var skip = fed.barred().getOrDefault(pos, java.util.Set.of());
        for (var key : fed.served().keySet())
        {
            if (skip.contains(key) || !fed.serves(key, pos) || !visited.add(key))
                continue;
            names.add(java.util.Map.entry(key.nearLevel(), key.nearCore()));
            var near = level.getServer().getLevel(key.nearLevel());
            if (near == null)
                continue;
            names.addAll(VoidEnergy.drawsFromHere(near, key.nearCore()));
            addFeedNames(near, key.nearCore(), names, visited);
        }
    }

    /**
     * Replaces the reaches a level's grid makes.
     */
    static void set(ServerLevel level, List<Reach> reaches)
    {
        if (reaches.isEmpty() && !BY_NEAR.containsKey(level.dimension()))
            return;
        if (reaches.isEmpty())
            BY_NEAR.remove(level.dimension());
        else
            BY_NEAR.put(level.dimension(), List.copyOf(reaches));
        BY_FAR.clear();
        BY_NEAR.values().forEach(list -> list.forEach(reach -> BY_FAR.computeIfAbsent(reach.farLevel(), key -> new ArrayList<>()).add(reach)));
    }

    /**
     * The reaches coming out into a level, fresh ones only.
     */
    public static List<Reach> into(ServerLevel level)
    {
        var reaches = BY_FAR.get(level.dimension());
        if (reaches == null)
            return List.of();
        long now = level.getServer().getTickCount();
        return reaches.stream().filter(reach -> now - reach.builtAt() <= STALE_TICKS).toList();
    }

    /**
     * What is left of a Deep field past this portal core, or 0 when none reaches out of it.
     */
    public static float reachAt(ServerLevel level, BlockPos core)
    {
        float best = 0;
        for (var reach : into(level))
        {
            if (reach.farCore().equals(core))
                best = Math.max(best, (float) reach.radius());
        }
        return best;
    }

    /**
     * Takes up to amount for pos through the Deep fields reaching it, from the grids they belong to.
     */
    public static long draw(ServerLevel level, BlockPos pos, long amount)
    {
        long got = 0;
        for (var reach : into(level))
        {
            if (got >= amount)
                break;
            if (!direct(level, reach, pos))
                continue;
            var near = level.getServer().getLevel(reach.nearLevel());
            if (near != null)
                got += VoidEnergy.drawHere(near, reach.nearCore(), amount - got);
        }
        return got;
    }

    /**
     * Names what a draw at pos takes through the Deep fields reaching it: each near core it is taken at, and what a draw there takes from at home.
     */
    public static java.util.Set<Object> drawsFrom(ServerLevel level, BlockPos pos)
    {
        var names = new java.util.HashSet<Object>();
        var visited = new java.util.HashSet<Object>();
        addFeedNames(level, pos, names, visited);
        for (var reach : into(level))
        {
            if (!direct(level, reach, pos))
                continue;
            names.add(java.util.Map.entry(reach.nearLevel(), reach.nearCore()));
            var near = level.getServer().getLevel(reach.nearLevel());
            if (near != null)
            {
                names.addAll(VoidEnergy.drawsFromHere(near, reach.nearCore()));
                addFeedNames(near, reach.nearCore(), names, visited);
            }
        }
        return names;
    }

    /**
     * What one near core could give a draw through it.
     *
     * @param names     what a draw at the core takes from, as {@link VoidEnergy#drawsFromHere} names it
     * @param exclusive what waits at the core alone
     * @param total     all it could give, what waits there included
     */
    record CoreSupply(java.util.Set<Object> names, long exclusive, long total)
    {
    }

    /** Past this many cores sharing energy with each other, those drawing on nothing in common are picked greedily rather than every way. */
    private static final int MOST_APART_EXACT = 12;

    /**
     * What several near cores give together. What waits at each core alone adds up. Of what is routed to them, cores whose names don't meet draw on
     * energy that never competes, so theirs adds up too, while cores sharing a name share that energy: the most a set of cores drawing on nothing in
     * common could get counts, which never overstates what they give together.
     */
    static long combine(List<CoreSupply> cores)
    {
        long own = 0;
        var shared = new long[cores.size()];
        for (int i = 0; i < cores.size(); i++)
        {
            var core = cores.get(i);
            long exclusive = Math.clamp(core.exclusive(), 0, Math.max(0, core.total()));
            own = saturated(own, exclusive);
            shared[i] = Math.max(0, core.total() - exclusive);
        }

        int count = cores.size();
        var meets = new boolean[count][count];
        for (int a = 0; a < count; a++)
            for (int b = a + 1; b < count; b++)
                meets[a][b] = meets[b][a] = !java.util.Collections.disjoint(cores.get(a).names(), cores.get(b).names());

        // Cores linked by shared names are weighed together; separate links never compete, so each adds what it gives
        var seen = new boolean[count];
        long routed = 0;
        for (int first = 0; first < count; first++)
        {
            if (seen[first])
                continue;
            var linked = new ArrayList<Integer>();
            var open = new java.util.ArrayDeque<Integer>();
            open.add(first);
            seen[first] = true;
            while (!open.isEmpty())
            {
                int core = open.poll();
                linked.add(core);
                for (int other = 0; other < count; other++)
                {
                    if (!seen[other] && meets[core][other])
                    {
                        seen[other] = true;
                        open.add(other);
                    }
                }
            }
            routed = saturated(routed, mostApart(linked, meets, shared));
        }
        return saturated(own, routed);
    }

    /**
     * @return the most the shared parts of a set of linked cores whose names never meet give together
     */
    private static long mostApart(List<Integer> linked, boolean[][] meets, long[] shared)
    {
        int count = linked.size();
        if (count > MOST_APART_EXACT)
        {
            var order = linked.stream().sorted((a, b) -> Long.compare(shared[b], shared[a])).toList();
            var picked = new ArrayList<Integer>();
            long total = 0;
            for (int core : order)
            {
                if (picked.stream().noneMatch(other -> meets[core][other]))
                {
                    picked.add(core);
                    total = saturated(total, shared[core]);
                }
            }
            return total;
        }

        long best = 0;
        for (int set = 1; set < 1 << count; set++)
        {
            long total = 0;
            var apart = true;
            for (int a = 0; a < count && apart; a++)
            {
                if ((set & 1 << a) == 0)
                    continue;
                for (int b = a + 1; b < count && apart; b++)
                    apart = (set & 1 << b) == 0 || !meets[linked.get(a)][linked.get(b)];
                total = saturated(total, shared[linked.get(a)]);
            }
            if (apart)
                best = Math.max(best, total);
        }
        return best;
    }

    private static long saturated(long a, long b)
    {
        return b >= Long.MAX_VALUE / 2 - a ? Long.MAX_VALUE / 2 : a + b;
    }

    public static long available(ServerLevel level, BlockPos pos)
    {
        // Reaches out of one core share that core's pool, so it counts once
        var counted = new java.util.HashSet<java.util.Map.Entry<ResourceKey<Level>, BlockPos>>();
        var cores = new ArrayList<CoreSupply>();
        java.util.Set<Object> here = null;
        for (var reach : into(level))
        {
            if (!direct(level, reach, pos) || !counted.add(java.util.Map.entry(reach.nearLevel(), reach.nearCore())))
                continue;
            var near = level.getServer().getLevel(reach.nearLevel());
            if (near == null)
                continue;
            var names = VoidEnergy.drawsFromHere(near, reach.nearCore());
            // A reach coming out into its own level may land where that same grid already covers, which is counted here already
            if (near == level)
            {
                if (here == null)
                    here = VoidEnergy.drawsFromHere(level, pos);
                if (!java.util.Collections.disjoint(here, names))
                    continue;
            }
            cores.add(new CoreSupply(names, VoidEnergy.exclusive(near, reach.nearCore()), VoidEnergy.availableHere(near, reach.nearCore())));
        }
        return combine(cores);
    }

    public static void clear()
    {
        BY_NEAR.clear();
        BY_FAR.clear();
        FED.clear();
    }
}
