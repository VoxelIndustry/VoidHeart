package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import net.voxelindustry.voidheart.common.content.glebe.LeaningPatches;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** How the glebes in sight bow, as their chunks tell it ({@link LeaningPatches}), kept for the threads chunks are drawn on as {@link ShownTempers} is. */
public final class ShownLeaning
{
    private static final Map<Long, LeaningPatches> CHUNKS = new ConcurrentHashMap<>();
    private static final Set<LevelChunk>           HEARD  = Collections.newSetFromMap(new WeakHashMap<>());

    private ShownLeaning()
    {
    }

    public static void register()
    {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) ->
        {
            if (HEARD.add(chunk))
                chunk.onAttachedSet(LeaningPatches.Attached.SHOWN).register((before, now) -> show(level, chunk, now));
            show(level, chunk, chunk.getAttached(LeaningPatches.Attached.SHOWN));
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> CHUNKS.remove(chunk.getPos().pack()));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> CHUNKS.clear());
    }

    /** How the plant drawn at a place bows, or null for one that doesn't, or one drawn out of the world. */
    public static @Nullable Leaning at(BlockAndTintGetter level, BlockPos pos)
    {
        if (CHUNKS.isEmpty() || level instanceof GlebeTints.Wilting || level == BlockAndTintGetter.EMPTY)
            return null;
        var chunk = CHUNKS.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? null : chunk.leaning(pos.getX(), pos.getY(), pos.getZ());
    }

    /** The steps the patch round a place has taken, for game tests. */
    public static int step(BlockPos pos)
    {
        var chunk = CHUNKS.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        return chunk == null ? 0 : chunk.at(pos.getX(), pos.getZ()).step();
    }

    private static void show(ClientLevel level, LevelChunk chunk, @Nullable LeaningPatches now)
    {
        var pos = chunk.getPos();
        var before = now == null ? CHUNKS.remove(pos.pack()) : CHUNKS.put(pos.pack(), now);
        if (Objects.equals(before, now))
            return;
        var sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++)
        {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(GlebeCellModel::draws))
                continue;
            int y = chunk.getSectionYFromSectionIndex(i);
            level.setSectionRangeDirty(pos.x(), y, pos.z(), pos.x(), y, pos.z());
        }
    }
}
