package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A docked breach's harvest, which halts only while its tentacle has fallen loose or been torn away: its front eats out a ring at a time from past its pools ({@link HarvestRing}, {@link HarvestStrip}),
 * faster for every capillary tower standing whole ({@link CapillaryTowers}). What it passes while unloaded it eats when the land next loads, a chunk at a
 * time, so the front's ring is never left with gaps. The ring it is on and how far round are kept in the breach; what it still owes the land it skipped
 * is kept only while running, the land itself telling what is left, as a column done is done.
 */
public final class BreachHarvest
{
    // Columns a tick with no towers, and how many more each whole tower adds; columns a tick it catches up on land it skipped
    public static final float COLUMNS_PER_TICK = 0.5F;
    public static final float PER_TOWER        = 0.08F;
    public static final int   CATCH_UP_PER_TICK = 32;

    private static final Int2ObjectOpenHashMap<List<int[]>> RINGS    = new Int2ObjectOpenHashMap<>();
    private static final Map<Long, Float>                   CARRY    = new HashMap<>();
    private static final Map<Long, ArrayDeque<long[]>>      CATCH_UP = new HashMap<>();

    private BreachHarvest()
    {
    }

    public static void install()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            RINGS.clear();
            CARRY.clear();
            CATCH_UP.clear();
        });
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, newChunk) ->
        {
            if (level.dimension() == Level.OVERWORLD)
                loaded(level, chunk.getPos());
        });
    }

    private static List<int[]> ring(int radius)
    {
        if (RINGS.size() > 512)
            RINGS.clear();
        return RINGS.computeIfAbsent(radius, HarvestRing::ring);
    }

    /**
     * A chunk loaded: the land in it the front passed over while it lay unloaded is owed.
     */
    private static void loaded(ServerLevel level, ChunkPos chunk)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return;
        for (var breach : state.all())
        {
            if (breach.harvestRadius() <= 0)
                continue;
            double dx = chunk.getMiddleBlockX() - breach.x(), dz = chunk.getMiddleBlockZ() - breach.z();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance + 12 < HarvestRing.START || distance - 12 > breach.harvestRadius())
                continue;
            CATCH_UP.computeIfAbsent(breach.node(), node -> new ArrayDeque<>()).add(new long[] { chunk.x(), chunk.z(), 0 });
        }
    }

    /**
     * Moves the front on and catches up on skipped land. Called by the core each tick.
     *
     * @return whether the breach changed
     */
    static boolean tick(ServerLevel level, BlockPos core, Breach breach)
    {
        if (!breach.isHarvesting())
            return false;
        int towers = CapillaryTowers.tick(level, breach);
        boolean changed = false;
        if (breach.harvestRadius() <= 0)
        {
            breach.setHarvest(HarvestRing.START, 0);
            changed = true;
        }
        float carry = CARRY.getOrDefault(breach.node(), 0F) + COLUMNS_PER_TICK + PER_TOWER * towers;
        int radius = breach.harvestRadius(), index = breach.harvestIndex();
        while (carry >= 1)
        {
            carry--;
            var ring = ring(radius);
            if (index >= ring.size())
            {
                radius++;
                index = 0;
                continue;
            }
            var column = ring.get(index++);
            int x = core.getX() + column[0], z = core.getZ() + column[1];
            // Unloaded, it is eaten when it loads
            if (level.isLoaded(new BlockPos(x, level.getSeaLevel(), z)))
                HarvestStrip.column(level, x, z, raft(core, breach));
        }
        CARRY.put(breach.node(), carry);
        if (radius != breach.harvestRadius() || index != breach.harvestIndex())
        {
            breach.setHarvest(radius, index);
            changed = true;
        }
        catchUp(level, core, breach);
        return changed;
    }

    private static void catchUp(ServerLevel level, BlockPos core, Breach breach)
    {
        var queue = CATCH_UP.get(breach.node());
        if (queue == null || queue.isEmpty())
            return;
        int budget = CATCH_UP_PER_TICK;
        int[] front = front(breach);
        while (budget > 0 && !queue.isEmpty())
        {
            var entry = queue.peek();
            var chunk = new ChunkPos((int) entry[0], (int) entry[1]);
            if (!level.hasChunk(chunk.x(), chunk.z()))
            {
                queue.poll();
                continue;
            }
            while (budget > 0 && entry[2] < 256)
            {
                int local = (int) entry[2]++;
                int x = chunk.getMinBlockX() + (local & 15), z = chunk.getMinBlockZ() + (local >> 4);
                if (HarvestRing.passed(x - core.getX(), z - core.getZ(), breach.harvestRadius(), front))
                {
                    HarvestStrip.column(level, x, z, raft(core, breach));
                    budget--;
                }
            }
            if (entry[2] >= 256)
                queue.poll();
        }
    }

    /**
     * Which wet columns the harvest rafts: the breach's raft carried on past its front's reach, its skerries as thin as at the edge of that reach.
     */
    private static FleshBlocks.RaftRule raft(BlockPos core, Breach breach)
    {
        return (x, z) -> RaftFront.rafted(breach.seed(), x - core.getX(), z - core.getZ());
    }

    /**
     * Moves a breach's front out to a radius at once, for review, owing every loaded chunk it passed the land in it.
     */
    public static void jump(ServerLevel level, Breach breach, int radius)
    {
        breach.setHarvest(Math.max(HarvestRing.START, radius), 0);
        BreachState.get(level).changed();
        int chunks = (radius >> 4) + 1;
        int cx = breach.x() >> 4, cz = breach.z() >> 4;
        for (int dx = -chunks; dx <= chunks; dx++)
            for (int dz = -chunks; dz <= chunks; dz++)
                if (level.hasChunk(cx + dx, cz + dz))
                    loaded(level, new ChunkPos(cx + dx, cz + dz));
    }

    /**
     * Whether a spot lies in land a harvesting breach's front has passed over.
     */
    public static @org.jspecify.annotations.Nullable Breach harvesting(ServerLevel level, double x, double z)
    {
        return harvesting(level, x, z, false);
    }

    /**
     * Whether a spot lies in land a breach's front has passed over, the breach whose harvest runs if {@code running}, else any that ever harvested.
     */
    public static @org.jspecify.annotations.Nullable Breach harvesting(ServerLevel level, double x, double z, boolean running)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return null;
        for (var breach : state.all())
            if (breach.harvestRadius() > 0 && (!running || breach.isHarvesting())
                && HarvestRing.passed((int) Math.floor(x) - breach.x(), (int) Math.floor(z) - breach.z(), breach.harvestRadius(), front(breach)))
                return breach;
        return null;
    }

    /**
     * The column of its current ring a breach's front stands at, or null once it has gone all round it.
     */
    private static int @org.jspecify.annotations.Nullable [] front(Breach breach)
    {
        var ring = ring(breach.harvestRadius());
        return breach.harvestIndex() < ring.size() ? ring.get(breach.harvestIndex()) : null;
    }
}
