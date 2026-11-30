package net.voxelindustry.voidheart.common.content.recollection;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every building a Boundless Memoriam remembers, by the id its item and projector carry. Kept in the overworld's saved data, so a recording follows its
 * memoriam into any dimension.
 */
public final class BuildRecordings extends SavedData
{
    public static final Codec<BuildRecordings> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BuildRecording.CODEC)
            .xmap(BuildRecordings::new, recordings -> recordings.recordings);

    public static final SavedDataType<BuildRecordings> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "build_recordings"),
            BuildRecordings::new, CODEC, null);

    private final Map<UUID, BuildRecording> recordings = new HashMap<>();

    public BuildRecordings()
    {
    }

    private BuildRecordings(Map<UUID, BuildRecording> recordings)
    {
        this.recordings.putAll(recordings);
    }

    public static BuildRecordings get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static @Nullable BuildRecording find(MinecraftServer server, UUID id)
    {
        return get(server).recordings.get(id);
    }

    /** Keeps a recording under a new id. */
    public static UUID keep(MinecraftServer server, BuildRecording recording)
    {
        var id = UUID.randomUUID();
        var all = get(server);
        all.recordings.put(id, recording);
        all.setDirty();
        return id;
    }

    /** Forgets a recording replaced by a new one on the same memoriam. */
    public static void forget(MinecraftServer server, UUID id)
    {
        var all = get(server);
        if (all.recordings.remove(id) != null)
            all.setDirty();
    }
}
