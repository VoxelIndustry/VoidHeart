package net.voxelindustry.voidheart.client.render.overgrowth;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureSown;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whose Verdure grows in the chunks in sight, as they tell it ({@link VerdureSown}), for {@link VerdureModel} to draw it by. Chunks are drawn on several
 * threads at once, which read this while the game's own writes it.
 */
public final class ShownVerdure
{
    private static final Map<Long, VerdureSown> CHUNKS = new ConcurrentHashMap<>();
    /** The chunks already listened to, as one the server sends again is loaded again. */
    private static final Set<LevelChunk>        HEARD  = Collections.newSetFromMap(new WeakHashMap<>());

    private ShownVerdure()
    {
    }

    public static void register()
    {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) ->
        {
            if (HEARD.add(chunk))
                chunk.onAttachedSet(VerdureSown.SOWN).register((before, now) -> show(level, chunk, now));
            show(level, chunk, chunk.getAttached(VerdureSown.SOWN));
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> CHUNKS.remove(chunk.getPos().pack()));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> CHUNKS.clear());
    }

    static @Nullable VerdureSown at(BlockPos pos)
    {
        return CHUNKS.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
    }

    private static void show(ClientLevel level, LevelChunk chunk, @Nullable VerdureSown now)
    {
        var pos = chunk.getPos();
        var before = now == null ? CHUNKS.remove(pos.pack()) : CHUNKS.put(pos.pack(), now);
        if (java.util.Objects.equals(before, now))
            return;
        level.setSectionRangeDirty(pos.x(), SectionPos.blockToSectionCoord(level.getMinY()), pos.z(), pos.x(), SectionPos.blockToSectionCoord(level.getMaxY()), pos.z());
    }
}
