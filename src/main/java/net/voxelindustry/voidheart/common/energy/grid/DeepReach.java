package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where Deep azurium's fields reach through open portal-frame pairs. A Deep pylon's field holding a portal's core continues out of its partner, with
 * what is left of its radius past that core, so machines on the far side draw from the grid at home. Coming into a pocket, it carries on out of the
 * pocket's other portals within what is left, once. Only portal frames carry it, never the armillary's rifts.
 * <p>
 * Each grid lists the reaches its Deep pylons make when it rebuilds, and a far-side draw is taken at the near core, which lies inside the Deep field.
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
     * The reaches a Deep pylon's field makes through the portal cores it holds, open ones only. A reach coming into a pocket from outside carries on
     * out through the other open portals it holds there, once: every portal pair has one end in a pocket, so this is the only way a Deep field links
     * two places outside. The onward reach is still drawn on at the first near core, so it never goes through the pocket's own grid.
     */
    static List<Reach> through(ServerLevel level, BlockPos bundle, int radius)
    {
        var reaches = new ArrayList<Reach>();
        long now = level.getServer().getTickCount();
        var held = openCoresAround(level, bundle, radius);
        var heldPositions = new java.util.HashSet<BlockPos>();
        held.forEach(core -> heldPositions.add(core.getBlockPos()));
        for (var core : held)
        {
            double left = radius - Math.sqrt(bundle.distSqr(core.getBlockPos()));
            if (left <= 0)
                continue;
            var link = core.getLink();
            var reach = new Reach(level.dimension(), bundle.immutable(), core.getBlockPos().immutable(), core.getPortalMiddlePos(true),
                    link.world(), link.pos().immutable(), left, now);
            reaches.add(reach);

            if (level.dimension().equals(VoidHeart.VOID_WORLD_KEY) || !reach.farLevel().equals(VoidHeart.VOID_WORLD_KEY))
                continue;
            var pocket = level.getServer().getLevel(VoidHeart.VOID_WORLD_KEY);
            // A failed reactor's dead zone cuts the field where it comes into the pocket, as it cuts every draw there
            if (pocket == null || ReactorScars.inDeadZone(pocket, reach.farCore()))
                continue;
            for (var exit : openCoresAround(pocket, reach.farCore(), (int) Math.ceil(reach.radius())))
            {
                // A pocket portal leading back to a core this field already holds only loops home
                if (exit.getLink().world().equals(level.dimension()) && heldPositions.contains(exit.getLink().pos()))
                    continue;
                if (ReactorScars.inDeadZone(pocket, exit.getBlockPos()))
                    continue;
                var onward = onward(reach, exit.getBlockPos(), exit.getLink().world(), exit.getLink().pos());
                if (onward != null)
                    reaches.add(onward);
            }
        }
        return reaches;
    }

    /**
     * The reach carrying on out of a pocket through another portal there, or null when that portal lies past what is left of it or is the one it came
     * in by. It keeps the first near core, where its draws are taken.
     *
     * @param exit     the pocket's core it leaves by
     * @param outLevel where that core's partner stands
     * @param out      that partner, which the onward reach is centered on
     */
    static @org.jspecify.annotations.Nullable Reach onward(Reach into, BlockPos exit, ResourceKey<Level> outLevel, BlockPos out)
    {
        if (exit.equals(into.farCore()))
            return null;
        double left = into.radius() - Math.sqrt(into.farCore().distSqr(exit));
        if (left <= 0)
            return null;
        return new Reach(into.nearLevel(), into.bundle(), into.nearCore(), into.nearMiddle(), outLevel, out.immutable(), left, into.builtAt());
    }

    /**
     * Linked, open portal cores in the loaded chunks within radius of center.
     */
    private static List<PortalFrameCoreTile> openCoresAround(ServerLevel level, BlockPos center, int radius)
    {
        var cores = new ArrayList<PortalFrameCoreTile>();
        for (int chunkX = (center.getX() - radius) >> 4; chunkX <= (center.getX() + radius) >> 4; chunkX++)
        {
            for (int chunkZ = (center.getZ() - radius) >> 4; chunkZ <= (center.getZ() + radius) >> 4; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (entity instanceof PortalFrameCoreTile core && core.getLink() != null && !core.isBroken() && !core.isDark())
                        cores.add(core);
                }
            }
        }
        return cores;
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
            if (!reach.covers(pos))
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
        for (var reach : into(level))
        {
            if (!reach.covers(pos))
                continue;
            names.add(java.util.Map.entry(reach.nearLevel(), reach.nearCore()));
            var near = level.getServer().getLevel(reach.nearLevel());
            if (near != null)
                names.addAll(VoidEnergy.drawsFromHere(near, reach.nearCore()));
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
            if (!reach.covers(pos) || !counted.add(java.util.Map.entry(reach.nearLevel(), reach.nearCore())))
                continue;
            var near = level.getServer().getLevel(reach.nearLevel());
            if (near == null)
                continue;
            var names = VoidEnergy.drawsFromHere(near, reach.nearCore());
            // A reach carried out of a pocket back into its own level may land where that same grid already covers, which is counted here already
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
    }
}
