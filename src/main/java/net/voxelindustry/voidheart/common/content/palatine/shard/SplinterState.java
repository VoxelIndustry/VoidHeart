package net.voxelindustry.voidheart.common.content.palatine.shard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** How many splinters each player has taken from each of the halls' fallen shards. Kept with the halls' own level. */
public final class SplinterState extends SavedData
{
    private record Taken(UUID player, long shard, int count)
    {
        static final Codec<Taken> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Taken::player),
                Codec.LONG.fieldOf("shard").forGetter(Taken::shard),
                Codec.INT.fieldOf("count").forGetter(Taken::count)
        ).apply(instance, Taken::new));
    }

    private static final Codec<SplinterState> CODEC = Taken.CODEC.listOf().optionalFieldOf("taken", List.of()).codec().xmap(SplinterState::new, SplinterState::taken);

    public static final SavedDataType<SplinterState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_splinters"), SplinterState::new, CODEC, null);

    private final Map<UUID, Map<Long, Integer>> players = new HashMap<>();

    public SplinterState()
    {
    }

    private SplinterState(List<Taken> saved)
    {
        saved.forEach(taken -> players.computeIfAbsent(taken.player(), id -> new HashMap<>()).put(taken.shard(), taken.count()));
    }

    private List<Taken> taken()
    {
        var list = new ArrayList<Taken>();
        players.forEach((player, shards) -> shards.forEach((shard, count) -> list.add(new Taken(player, shard, count))));
        return list;
    }

    public static SplinterState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    public int count(UUID player, long shard)
    {
        return players.getOrDefault(player, Map.of()).getOrDefault(shard, 0);
    }

    public void add(UUID player, long shard)
    {
        players.computeIfAbsent(player, id -> new HashMap<>()).merge(shard, 1, Integer::sum);
        setDirty();
    }

    public void forget(UUID player)
    {
        if (players.remove(player) != null)
            setDirty();
    }
}
