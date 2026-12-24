package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Gift;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which reliquaries each player has set a shard in, by where their cases stand, what each holds out to them and whether they have taken their one thing.
 * Kept with the halls' own level.
 */
public final class ReliquaryState extends SavedData
{
    /** One reliquary, as it stands for one player, by its case and its socket. */
    public record Opened(BlockPos at, BlockPos socket, List<Gift> gifts, boolean taken)
    {
        static final Codec<Opened> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Opened::at),
                BlockPos.CODEC.fieldOf("socket").forGetter(Opened::socket),
                Gift.CODEC.listOf().optionalFieldOf("gifts", List.of()).forGetter(Opened::gifts),
                Codec.BOOL.optionalFieldOf("taken", false).forGetter(Opened::taken)
        ).apply(instance, Opened::new));
    }

    private record Opener(UUID player, List<Opened> opened)
    {
        static final Codec<Opener> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Opener::player),
                Opened.CODEC.listOf().optionalFieldOf("opened", List.of()).forGetter(Opener::opened)
        ).apply(instance, Opener::new));
    }

    private static final Codec<ReliquaryState> CODEC = Opener.CODEC.listOf().optionalFieldOf("openers", List.of()).codec().xmap(ReliquaryState::new, ReliquaryState::openers);

    public static final SavedDataType<ReliquaryState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_reliquaries"), ReliquaryState::new, CODEC,
            null);

    private final Map<UUID, Map<BlockPos, Opened>> openers = new HashMap<>();

    public ReliquaryState()
    {
    }

    private ReliquaryState(List<Opener> saved)
    {
        for (var opener : saved)
        {
            var opened = openers.computeIfAbsent(opener.player(), player -> new LinkedHashMap<>());
            opener.opened().forEach(one -> opened.put(one.at(), one));
        }
    }

    private List<Opener> openers()
    {
        var list = new ArrayList<Opener>();
        openers.forEach((player, opened) -> list.add(new Opener(player, List.copyOf(opened.values()))));
        return list;
    }

    public static ReliquaryState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Opened> of(UUID player)
    {
        return List.copyOf(openers.getOrDefault(player, Map.of()).values());
    }

    public @Nullable Opened at(UUID player, BlockPos at)
    {
        return openers.getOrDefault(player, Map.of()).get(at);
    }

    public void put(UUID player, Opened opened)
    {
        openers.computeIfAbsent(player, id -> new LinkedHashMap<>()).put(opened.at(), opened);
        setDirty();
    }

    public void forget(UUID player, BlockPos at)
    {
        var opened = openers.get(player);
        if (opened != null && opened.remove(at) != null)
            setDirty();
    }
}
