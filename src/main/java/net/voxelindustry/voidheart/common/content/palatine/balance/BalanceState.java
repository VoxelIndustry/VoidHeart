package net.voxelindustry.voidheart.common.content.palatine.balance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.palatine.Balance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What each player has laid in the low pan of each of the halls' balances, by its socket, and how many times they traded there. Kept with the halls' own level. */
public final class BalanceState extends SavedData
{
    /**
     * One balance, as it stands for one player.
     *
     * @param pan  the middle of its high pan, feet height, and its radius
     * @param laid what lies in its low pan, or empty
     */
    public record Weighed(BlockPos socket, BlockPos pan, int radius, ItemStack laid, int trades)
    {
        static final Codec<Weighed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("socket").forGetter(Weighed::socket),
                BlockPos.CODEC.fieldOf("pan").forGetter(Weighed::pan),
                Codec.INT.fieldOf("radius").forGetter(Weighed::radius),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("laid", ItemStack.EMPTY).forGetter(Weighed::laid),
                Codec.INT.optionalFieldOf("trades", 0).forGetter(Weighed::trades)
        ).apply(instance, Weighed::new));

        static Weighed of(Balance balance)
        {
            return new Weighed(new BlockPos(balance.x(), balance.y(), balance.z()), new BlockPos(balance.panX(), balance.panY(), balance.panZ()), balance.radius(),
                    ItemStack.EMPTY, 0);
        }

        Balance balance()
        {
            return new Balance(socket.getX(), socket.getY(), socket.getZ(), pan.getX(), pan.getY(), pan.getZ(), radius);
        }

        Weighed with(ItemStack laid)
        {
            return new Weighed(socket, pan, radius, laid, trades);
        }

        Weighed traded()
        {
            return new Weighed(socket, pan, radius, ItemStack.EMPTY, trades + 1);
        }
    }

    private record Weigher(UUID player, List<Weighed> weighed)
    {
        static final Codec<Weigher> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Weigher::player),
                Weighed.CODEC.listOf().optionalFieldOf("weighed", List.of()).forGetter(Weigher::weighed)
        ).apply(instance, Weigher::new));
    }

    private static final Codec<BalanceState> CODEC = Weigher.CODEC.listOf().optionalFieldOf("weighers", List.of()).codec().xmap(BalanceState::new, BalanceState::weighers);

    public static final SavedDataType<BalanceState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_balances"), BalanceState::new, CODEC, null);

    private final Map<UUID, Map<BlockPos, Weighed>> weighers = new HashMap<>();

    public BalanceState()
    {
    }

    private BalanceState(List<Weigher> saved)
    {
        for (var weigher : saved)
        {
            var weighed = weighers.computeIfAbsent(weigher.player(), player -> new LinkedHashMap<>());
            weigher.weighed().forEach(one -> weighed.put(one.socket(), one));
        }
    }

    private List<Weigher> weighers()
    {
        var list = new ArrayList<Weigher>();
        weighers.forEach((player, weighed) -> list.add(new Weigher(player, List.copyOf(weighed.values()))));
        return list;
    }

    public static BalanceState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Every balance a player has something laid in. */
    public List<Weighed> laid(UUID player)
    {
        return weighers.getOrDefault(player, Map.of()).values().stream().filter(weighed -> !weighed.laid().isEmpty()).toList();
    }

    public @Nullable Weighed at(UUID player, BlockPos socket)
    {
        return weighers.getOrDefault(player, Map.of()).get(socket);
    }

    void put(UUID player, Weighed weighed)
    {
        weighers.computeIfAbsent(player, id -> new LinkedHashMap<>()).put(weighed.socket(), weighed);
        setDirty();
    }
}
