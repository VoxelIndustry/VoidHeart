package net.voxelindustry.voidheart.client.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.CellTempers;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.Lids;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The tempers of the glebe cells in sight and their lids, as their chunks tell them ({@link CellTempers}), for {@link GlebeCellModel} to draw both by. Chunks are
 * drawn on several threads at once, which read this while the game's own writes it.
 */
public final class ShownTempers
{
    private static final Map<Long, CellTempers> CHUNKS = new ConcurrentHashMap<>();
    /** The chunks already listened to, as one the server sends again is loaded again. */
    private static final Set<LevelChunk>        HEARD  = Collections.newSetFromMap(new WeakHashMap<>());

    private ShownTempers()
    {
    }

    public static void register()
    {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) ->
        {
            if (HEARD.add(chunk))
                chunk.onAttachedSet(CellTempers.Attached.SHOWN).register((before, now) -> show(level, chunk.getPos(), now));
            show(level, chunk.getPos(), chunk.getAttached(CellTempers.Attached.SHOWN));
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> CHUNKS.remove(chunk.getPos().pack()));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> CHUNKS.clear());
    }

    /** The temper of the cell drawn at a place, or null for one that shows none, or a plant drawn out of the world. */
    static @Nullable Allele at(BlockAndTintGetter level, BlockPos pos)
    {
        if (level instanceof GlebeTints.Wilting plant)
            return plant.temper;
        if (level == BlockAndTintGetter.EMPTY)
            return null;
        var chunk = CHUNKS.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? null : chunk.temper(pos.getX(), pos.getY(), pos.getZ());
    }

    /** The lids on what the cell drawn at a place bears; none for a plant drawn out of the world. */
    static Lids lids(BlockAndTintGetter level, BlockPos pos)
    {
        var chunk = level instanceof GlebeTints.Wilting || level == BlockAndTintGetter.EMPTY ? null : CHUNKS.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? Lids.NONE : chunk.lids(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Hands over every cell whose lids lift within a distance of a place. */
    static void opening(BlockPos near, int reach, Consumer<BlockPos> each)
    {
        var at = new BlockPos.MutableBlockPos();
        for (int x = near.getX() - reach >> 4; x <= near.getX() + reach >> 4; x++)
            for (int z = near.getZ() - reach >> 4; z <= near.getZ() + reach >> 4; z++)
            {
                var chunk = CHUNKS.get(ChunkPos.pack(x, z));
                if (chunk == null)
                    continue;
                for (var cell : chunk.at().int2IntEntrySet())
                {
                    if (CellTempers.lids(cell.getIntValue()) != Lids.OPEN)
                        continue;
                    int key = cell.getIntKey();
                    at.set((x << 4) + (key & 15), CellTempers.height(key), (z << 4) + (key >> 4 & 15));
                    if (at.distSqr(near) <= reach * reach)
                        each.accept(at);
                }
            }
    }

    private static void show(ClientLevel level, ChunkPos pos, @Nullable CellTempers now)
    {
        var before = now == null ? CHUNKS.remove(pos.pack()) : CHUNKS.put(pos.pack(), now);
        var sections = new LongOpenHashSet();
        differing(level, pos, before, now, sections);
        differing(level, pos, now, before, sections);
        for (long section : sections)
        {
            int x = SectionPos.x(section), y = SectionPos.y(section), z = SectionPos.z(section);
            level.setSectionRangeDirty(x, y, z, x, y, z);
        }
    }

    /** Gathers the sections holding a cell of one telling that shows otherwise in the other, if it stands far enough on to show anything. */
    private static void differing(ClientLevel level, ChunkPos pos, @Nullable CellTempers from, @Nullable CellTempers to, LongOpenHashSet sections)
    {
        if (from == null)
            return;
        var at = new BlockPos.MutableBlockPos();
        for (var cell : from.at().int2IntEntrySet())
        {
            int key = cell.getIntKey();
            if (to != null && to.at().getOrDefault(key, -1) == cell.getIntValue())
                continue;
            at.set(pos.getMinBlockX() + (key & 15), CellTempers.height(key), pos.getMinBlockZ() + (key >> 4 & 15));
            long section = SectionPos.asLong(at);
            if (sections.contains(section))
                continue;
            var state = level.getBlockState(at);
            if (state.hasProperty(GlebeCellBlock.STAGE) && state.getValue(GlebeCellBlock.STAGE) != Glebe.Stage.SPROUT.ordinal())
                sections.add(section);
        }
    }
}
