package net.voxelindustry.voidheart.common.content.palatine.stele;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Which leaf each high stele gave each player who read it, by its foot. Kept with the halls' own level. */
public final class SteleState extends SavedData
{
    private record Read(BlockPos at, SteleLeaf leaf)
    {
        static final Codec<Read> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Read::at),
                SteleLeaf.CODEC.fieldOf("leaf").forGetter(Read::leaf)
        ).apply(instance, Read::new));
    }

    private record Reader(UUID player, List<Read> read)
    {
        static final Codec<Reader> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Reader::player),
                Read.CODEC.listOf().optionalFieldOf("read", List.of()).forGetter(Reader::read)
        ).apply(instance, Reader::new));
    }

    private static final Codec<SteleState> CODEC = Reader.CODEC.listOf().optionalFieldOf("readers", List.of()).codec().xmap(SteleState::new, SteleState::readers);

    public static final SavedDataType<SteleState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_steles"), SteleState::new, CODEC, null);

    private final Map<UUID, Map<BlockPos, SteleLeaf>> readers = new HashMap<>();

    public SteleState()
    {
    }

    private SteleState(List<Reader> saved)
    {
        for (var reader : saved)
        {
            var read = readers.computeIfAbsent(reader.player(), player -> new LinkedHashMap<>());
            reader.read().forEach(one -> read.put(one.at(), one.leaf()));
        }
    }

    private List<Reader> readers()
    {
        var list = new ArrayList<Reader>();
        readers.forEach((player, read) -> list.add(new Reader(player, read.entrySet().stream().map(one -> new Read(one.getKey(), one.getValue())).toList())));
        return list;
    }

    public static SteleState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    public Collection<SteleLeaf> read(UUID player)
    {
        return List.copyOf(readers.getOrDefault(player, Map.of()).values());
    }

    /** The leaf a stele gave a player, or null if they haven't read it. */
    public @Nullable SteleLeaf at(UUID player, BlockPos at)
    {
        return readers.getOrDefault(player, Map.of()).get(at);
    }

    public void put(UUID player, BlockPos at, SteleLeaf leaf)
    {
        readers.computeIfAbsent(player, id -> new LinkedHashMap<>()).put(at, leaf);
        setDirty();
    }

    public void forget(UUID player)
    {
        if (readers.remove(player) != null)
            setDirty();
    }
}
