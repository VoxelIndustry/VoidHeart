package net.voxelindustry.voidheart.common.content.palatine.wreck;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.MendedSites;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.palatine.WreckBlocks;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.LongPredicate;

/**
 * The halls mending what the machines did, once every pylon of a site is shut down and a few minutes have passed: from the edge of its fields inward the
 * broken stone, the snapped piers and the dead lights are as they were, and the machines go down into the floor, the greatest from its head down. What of
 * the site isn't loaded meanwhile is mended as it next loads, and what a player built there is left alone.
 */
public final class WreckMending
{
    /** How long after its last pylon goes out the halls come for a site. */
    public static final int  WAIT_TICKS = 3600;
    /** How long mending one takes, and the fewest blocks a tick. */
    private static final int WAVE_TICKS = 1200, LEAST = 24;
    /** How far round a pylon the cells its site reaches into lie. */
    private static final int AROUND = 1;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;
    /** One block in this many is heard and seen going back. */
    private static final int HEARD = 40;

    /** A block to put back: what the halls had there, what the machines left, and when in the wave, 0 to 1. */
    private record Change(BlockPos pos, BlockState to, Block from, float when)
    {
    }

    private static final class Wave
    {
        final WreckState.Record record;
        final WreckSite site;
        final ArrayDeque<Long> toGather;
        final List<Change> changes = new ArrayList<>();
        final Long2IntOpenHashMap waiting = new Long2IntOpenHashMap();
        int next;

        Wave(WreckState.Record record, WreckSite site)
        {
            this.record = record;
            this.site = site;
            toGather = new ArrayDeque<>(record.left);
        }
    }

    private static final Map<Long, Wave> WAVES = new HashMap<>();
    /** Chunks loaded with something of a mended site still in them. */
    private static final LongArrayFIFOQueue LATE = new LongArrayFIFOQueue();
    /** Chunks loaded or first written round a pylon that is out, which may still hold its light. */
    private static final LongArrayFIFOQueue DIM = new LongArrayFIFOQueue();
    private static final int DIM_EACH = 16;
    /** What is going under and when it is gone. Each block keeps when it began, so one that was away takes it up again as it is back. */
    private static final Map<BlockPos, Long> SINKING = new HashMap<>();

    private WreckMending()
    {
    }

    static void register()
    {
        ServerLevelEvents.LOAD.register((server, level) ->
        {
            if (level.dimension() == VoidPalatine.WORLD_KEY)
                MendedSites.set(WreckState.get(level).mended());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            MendedSites.set(List.of());
            WAVES.clear();
            LATE.clear();
            DIM.clear();
            SINKING.clear();
        });
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
        {
            if (level.dimension() != VoidPalatine.WORLD_KEY)
                return;
            long at = chunk.getPos().pack();
            boolean late = false, dim = false;
            for (var record : WreckState.get(level).all())
            {
                late |= record.mended && record.left.contains(at);
                dim |= !record.mended && mayGlow(record, chunk.getPos());
            }
            if (late)
                LATE.enqueue(at);
            if (dim)
                DIM.enqueue(at);
        });
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidPalatine.WORLD_KEY && level.tickRateManager().runsNormally())
                tick(level);
        });
    }

    /** The site a pylon belongs to, or null for one that is none of the halls'. */
    public static @Nullable WreckSite siteOf(ServerLevel level, BlockPos pylon)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return null;
        return PalatinePlans.get(Palatine.key(level.getSeed()), NodePos.containing(pylon.getX(), pylon.getZ())).sites.stream()
                .filter(site -> site.has(pylon.getX(), pylon.getY(), pylon.getZ())).findFirst().orElse(null);
    }

    /** A pylon went out for good. Once all of its site's have, the halls come for it. */
    static void shut(ServerLevel level, BlockPos pylon)
    {
        var site = siteOf(level, pylon);
        if (site == null)
            return;
        var state = WreckState.get(level);
        var record = state.make(site.id(), pylon);
        record.shut.add(pylon.immutable());
        putOut(level, site, List.of(pylon), record.shut.size() >= site.pylons().size(), (x, z) -> true);
        if (record.shut.size() >= site.pylons().size() && record.mendAt == 0)
            record.mendAt = level.getGameTime() + WAIT_TICKS;
        state.setDirty();
    }

    /** Puts out the light of some of a site's pylons, and what lies on the great one with the last of them, over the columns asked for. */
    private static void putOut(ServerLevel level, WreckSite site, Collection<BlockPos> pylons, boolean all, WreckBlocks.IntBiPredicate column)
    {
        BiConsumer<BlockPos, BlockState> out = (pos, light) ->
        {
            if (column.test(pos.getX(), pos.getZ()) && level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LIGHT))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        };
        long key = Palatine.key(level.getSeed());
        for (var pylon : pylons)
            WreckBlocks.glow(key, new WreckSite.Pylon(pylon.getX(), pylon.getY(), pylon.getZ()), column, out);
        if (all && site.titan() != null)
            WreckBlocks.glow(site.titan(), out);
    }

    private static boolean mayGlow(WreckState.Record record, ChunkPos chunk)
    {
        return !record.shut.isEmpty() && Math.abs(record.at.getX() - chunk.getMiddleBlockX()) <= Palatine.PITCH
                && Math.abs(record.at.getZ() - chunk.getMiddleBlockZ()) <= Palatine.PITCH;
    }

    /** Puts out what light the pylons already out left in a chunk that was away, or that is written only now. */
    private static void dim(ServerLevel level, WreckState state, long at)
    {
        int x = ChunkPos.getX(at), z = ChunkPos.getZ(at);
        if (!level.hasChunk(x, z))
            return;
        for (var record : state.all())
        {
            var site = !record.mended && mayGlow(record, new ChunkPos(x, z)) ? find(level, record) : null;
            if (site != null)
                putOut(level, site, record.shut, record.shut.size() >= site.pylons().size(), (blockX, blockZ) -> blockX >> 4 == x && blockZ >> 4 == z);
        }
    }

    /** Has a block that was going under as its chunk went away gone when it should be. */
    static void sinksOn(ServerLevel level, BlockPos pos, long from)
    {
        if (level.dimension() == VoidPalatine.WORLD_KEY)
            SINKING.put(pos.immutable(), from + Sinks.SINK_TICKS);
    }

    /** Whether the casket here still holds something for a player, which it then has given them. */
    static boolean takes(ServerLevel level, BlockPos casket, ServerPlayer player)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return false;
        for (var site : PalatinePlans.get(Palatine.key(level.getSeed()), NodePos.containing(casket.getX(), casket.getZ())).sites)
        {
            if (site.titan() == null)
                continue;
            int[] at = site.titan().stash();
            if (at[0] != casket.getX() || at[1] != casket.getY() || at[2] != casket.getZ())
                continue;
            var pylon = site.pylons().getFirst();
            var state = WreckState.get(level);
            boolean first = state.make(site.id(), new BlockPos(pylon.x(), pylon.y(), pylon.z())).takers.add(player.getUUID());
            state.setDirty();
            return first;
        }
        return false;
    }

    /** Lets a player take from every casket again, for review. */
    public static void forget(ServerLevel level, ServerPlayer player)
    {
        var state = WreckState.get(level);
        state.all().forEach(record -> record.takers.remove(player.getUUID()));
        state.setDirty();
    }

    /** Has the halls come now for the nearest site whose pylons are all out, for review. */
    public static boolean hurry(ServerLevel level, BlockPos near)
    {
        var state = WreckState.get(level);
        var record = state.all().stream().filter(one -> one.mendAt > 0 && !one.mended).min(Comparator.comparingDouble(one -> one.at.distSqr(near))).orElse(null);
        if (record == null)
            return false;
        record.mendAt = level.getGameTime();
        state.setDirty();
        return true;
    }

    /** Winds down every loaded pylon of the site nearest a player, for review. */
    public static boolean shutNear(ServerLevel level, ServerPlayer player)
    {
        var plan = PalatinePlans.get(Palatine.key(level.getSeed()), NodePos.containing(player.getBlockX(), player.getBlockZ()));
        boolean any = false;
        for (var site : plan.sites)
        {
            if (!site.holds(player.getBlockX(), player.getBlockY(), player.getBlockZ()))
                continue;
            for (var pylon : site.pylons())
            {
                var pos = new BlockPos(pylon.x(), pylon.y(), pylon.z());
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof DisruptionPylonTile tile && tile.isRunning())
                {
                    tile.shutDown(level, player);
                    any = true;
                }
            }
        }
        return any;
    }

    private static void tick(ServerLevel level)
    {
        long time = level.getGameTime();
        var state = WreckState.get(level);
        for (var record : state.all())
        {
            if (record.mendAt > 0 && !record.mended && time >= record.mendAt)
                begin(level, state, record);
        }
        if (!LATE.isEmpty())
            mendLate(level, state, LATE.dequeueLong());
        for (int n = 0; n < DIM_EACH && !DIM.isEmpty(); n++)
            dim(level, state, DIM.dequeueLong());
        for (var waves = WAVES.values().iterator(); waves.hasNext(); )
        {
            if (run(level, state, waves.next()))
                waves.remove();
        }
        SINKING.entrySet().removeIf(sinking ->
        {
            if (time < sinking.getValue())
                return false;
            var pos = sinking.getKey();
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof Sinks)
                KnittingWalls.hush(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS));
            return true;
        });
    }

    private static @Nullable WreckSite find(ServerLevel level, WreckState.Record record)
    {
        return PalatinePlans.get(Palatine.key(level.getSeed()), NodePos.containing(record.at.getX(), record.at.getZ())).sites.stream()
                .filter(site -> site.id() == record.id).findFirst().orElse(null);
    }

    private static void begin(ServerLevel level, WreckState state, WreckState.Record record)
    {
        record.mended = true;
        var site = find(level, record);
        if (site != null)
        {
            long key = Palatine.key(level.getSeed());
            var middle = NodePos.containing(record.at.getX(), record.at.getZ());
            for (int j = -AROUND; j <= AROUND; j++)
            {
                for (int i = -AROUND; i <= AROUND; i++)
                {
                    var plan = PalatinePlans.get(key, new NodePos(middle.i() + i, middle.j() + j));
                    plan.chunksOf(site.id(), (x, z) -> record.left.add(ChunkPos.pack(x, z)));
                }
            }
            WAVES.put(record.id, new Wave(record, site));
        }
        state.setDirty();
        MendedSites.set(state.mended());
        WreckSync.send(level);
    }

    /** Works out what there is to put back a chunk a tick, then puts it back in order. @return whether it is done */
    private static boolean run(ServerLevel level, WreckState state, Wave wave)
    {
        if (!wave.toGather.isEmpty())
        {
            long chunk = wave.toGather.poll();
            int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
            if (level.hasChunk(x, z))
            {
                int before = wave.changes.size();
                gather(level, wave.site, x, z, wave.changes);
                wave.waiting.put(chunk, wave.changes.size() - before);
                if (wave.changes.size() == before)
                    done(state, wave.record, chunk);
            }
            if (wave.toGather.isEmpty())
                wave.changes.sort(Comparator.comparingDouble(Change::when));
            return false;
        }
        int each = Math.max(LEAST, wave.changes.size() / WAVE_TICKS + 1);
        KnittingWalls.hush(() ->
        {
            for (int i = 0; i < each && wave.next < wave.changes.size(); i++)
            {
                var change = wave.changes.get(wave.next++);
                if (!level.isLoaded(change.pos()))
                    continue;
                apply(level, change, wave.next % HEARD == 0, false);
                long chunk = ChunkPos.pack(change.pos());
                if (wave.waiting.addTo(chunk, -1) == 1)
                    done(state, wave.record, chunk);
            }
        });
        return wave.next >= wave.changes.size();
    }

    private static void done(WreckState state, WreckState.Record record, long chunk)
    {
        if (record.left.remove(chunk))
            state.setDirty();
    }

    /** Puts a chunk that wasn't loaded as its site was mended back all at once. */
    private static void mendLate(ServerLevel level, WreckState state, long chunk)
    {
        int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
        if (!level.hasChunk(x, z))
            return;
        for (var record : state.all())
        {
            if (!record.mended || !record.left.contains(chunk))
                continue;
            var site = find(level, record);
            if (site != null)
            {
                var changes = new ArrayList<Change>();
                gather(level, site, x, z, changes);
                KnittingWalls.hush(() -> changes.forEach(change -> apply(level, change, false, true)));
            }
            done(state, record, chunk);
        }
    }

    /** Everything in a chunk that isn't as it would be had the machines never come to a site. */
    private static void gather(ServerLevel level, WreckSite site, int chunkX, int chunkZ, List<Change> changes)
    {
        long key = Palatine.key(level.getSeed());
        int minX = chunkX << 4, minZ = chunkZ << 4;
        LongPredicate after = id -> id == site.id() || MendedSites.MENDED.test(id), before = id -> id != site.id() && MendedSites.MENDED.test(id);
        var ruin = new byte[256 * Palatine.HEIGHT];
        var whole = new byte[256 * Palatine.HEIGHT];
        PalatinePlans.paintChunk(key, minX, minZ, ruin, before);
        PalatinePlans.paintChunk(key, minX, minZ, whole, after);
        var things = new HashSet<Long>();
        WreckBlocks.each(site, (pos, state) ->
        {
            if (pos.getX() >> 4 != chunkX || pos.getZ() >> 4 != chunkZ)
                return;
            things.add(pos.asLong());
            changes.add(new Change(pos, at(key, whole, minX, minZ, pos.getX(), pos.getY(), pos.getZ(), after), state.getBlock(), 0));
        });
        // What light is left, the chunk having been away as its pylon went out
        WreckBlocks.glowIn(key, site, chunkX, chunkZ, (pos, state) ->
        {
            if (things.add(pos.asLong()))
                changes.add(new Change(pos, at(key, whole, minX, minZ, pos.getX(), pos.getY(), pos.getZ(), after), state.getBlock(), 0));
        });
        var chunk = level.getChunk(chunkX, chunkZ);
        var cursor = new BlockPos.MutableBlockPos();
        for (int y = Palatine.MIN_Y; y <= Palatine.MAX_Y; y++)
        {
            for (int i = 0; i < 256; i++)
            {
                int x = minX + (i & 15), z = minZ + (i >> 4), index = CellPlan.index(i & 15, y, i >> 4);
                var was = PalatineMaterial.of(ruin[index]);
                var is = PalatineMaterial.of(whole[index]);
                // What a player took while nothing knit there goes back with the rest
                if (was == is && (is.isAir() || !site.holds(x, y, z) || !chunk.getBlockState(cursor.set(x, y, z)).isAir()))
                    continue;
                if (things.contains(BlockPos.asLong(x, y, z)))
                    continue;
                changes.add(new Change(new BlockPos(x, y, z), at(key, whole, minX, minZ, x, y, z, after), PalatineBlocks.state(was, x, y, z).getBlock(), when(site, was, x, y, z)));
            }
        }
    }

    private static BlockState at(long key, byte[] column, int minX, int minZ, int x, int y, int z, LongPredicate mended)
    {
        var material = PalatineMaterial.of(column[CellPlan.index(x - minX, y, z - minZ)]);
        return material.isAir() ? Blocks.AIR.defaultBlockState() : PalatineBlocks.state(material, x, y, z, (nx, ny, nz) ->
        {
            if (nx >= minX && nx < minX + 16 && nz >= minZ && nz < minZ + 16 && ny >= Palatine.MIN_Y && ny <= Palatine.MAX_Y)
                return PalatineMaterial.of(column[CellPlan.index(nx - minX, ny, nz - minZ)]);
            return PalatinePlans.materialAt(key, nx, ny, nz, mended);
        });
    }

    /** From the fields' edge inward, but the greatest machine from its head down, so that whoever stands on it is let down with it. */
    private static float when(WreckSite site, PalatineMaterial was, int x, int y, int z)
    {
        if (site.titan() != null && was.ordinal() >= PalatineMaterial.PLATE.ordinal())
            return 0.1F + 0.9F * (1 - Math.clamp((y - site.titan().floor()) / 96F, 0, 1));
        double nearest = Double.MAX_VALUE;
        for (var pylon : site.pylons())
        {
            double dx = x - pylon.x(), dy = y - pylon.y() - WreckSite.Pylon.CORE, dz = z - pylon.z();
            nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
        }
        return 1 - Math.min(1, (float) Math.sqrt(nearest) / WreckSite.Pylon.REACH);
    }

    private static void apply(ServerLevel level, Change change, boolean heard, boolean atOnce)
    {
        var pos = change.pos();
        var now = level.getBlockState(pos);
        if (now == change.to())
            return;
        // Whatever a player put here is theirs, unless it is the very kind the machines left, which can't be told apart
        if (!now.isAir() && !now.canBeReplaced() && now.getBlock() != change.from())
            return;
        if (!atOnce && level.getBlockEntity(pos) instanceof Sinks sinks)
        {
            long time = level.getGameTime();
            sinks.sinkFrom(time);
            SINKING.put(pos, time + Sinks.SINK_TICKS);
            level.playSound(null, pos, VoidHeartSounds.DAEDALUS_WALL_KNIT, SoundSource.BLOCKS, 2, 0.4F);
            return;
        }
        if (!change.to().isAir() && now.isAir()
                && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), creature -> creature.isAlive() && !creature.isSpectator()).isEmpty())
        {
            // Left to the walls' own knitting, which squeezes whoever stands there out first
            KnittingWalls.leaveOpen(level, pos);
            return;
        }
        level.setBlock(pos, change.to(), FLAGS);
        // What a player had taken grew back from nothing, and so gives nothing when taken again
        if (now.isAir() && !change.to().isAir() && change.to().is(change.from()))
            KnittingWalls.grownBack(level, pos);
        if (!heard)
            return;
        var shown = change.to().isAir() ? now : change.to();
        level.playSound(null, pos, VoidHeartSounds.DAEDALUS_WALL_KNIT, SoundSource.BLOCKS, 0.9F, 0.6F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shown), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.6, 0.6, 0.6, 0.02);
    }
}
