package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.last.Hauls;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Every player's worlds adrift, kept with them rather than with a table. */
public final class AdriftWorlds extends SavedData
{
    public static final Codec<AdriftWorlds> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Adrift.CODEC)
            .xmap(AdriftWorlds::new, worlds -> worlds.byPlayer)
            .fieldOf("adrift").codec();

    public static final SavedDataType<AdriftWorlds> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "conquest_adrift"),
            AdriftWorlds::new,
            CODEC,
            null);

    private final Map<UUID, Adrift> byPlayer;

    public AdriftWorlds()
    {
        this(Map.of());
    }

    private AdriftWorlds(Map<UUID, Adrift> byPlayer)
    {
        this.byPlayer = new HashMap<>(byPlayer);
    }

    /** A player's worlds as they are now, whoever was due come in. */
    public static Adrift of(MinecraftServer server, UUID player)
    {
        var worlds = get(server);
        var adrift = worlds.byPlayer.computeIfAbsent(player, id ->
                new Adrift(server.overworld().getSeed() ^ id.getMostSignificantBits() ^ id.getLeastSignificantBits()));
        if (adrift.settle(now(server)))
            worlds.setDirty();
        return adrift;
    }

    /** Whatever changes a player's worlds goes through here, to be saved. */
    public static <T> T change(MinecraftServer server, UUID player, BiFunction<Adrift, Long, T> change)
    {
        var result = change.apply(of(server, player), now(server));
        get(server).setDirty();
        return result;
    }

    /** How much a player's table takes of an essence: for rites they have studied while it shows a war being fought, and otherwise for the next world to come. */
    public static int room(MinecraftServer server, UUID player, EssenceType essence, boolean fights)
    {
        var adrift = of(server, player);
        if (!fights)
            return adrift.room(essence, now(server));
        return ConquestRewards.anyKnows(server, player, ConquestRewards.RITES) ? adrift.aid().room(essence) : 0;
    }

    public static int pour(MinecraftServer server, UUID player, EssenceType essence, int amount, boolean fights)
    {
        return change(server, player, (adrift, now) -> fights ? adrift.aid().pour(essence, amount) : adrift.pour(essence, amount, now));
    }

    /** What a player has seen hauled in, asked without giving worlds to whoever has none yet. */
    public static Hauls hauls(MinecraftServer server, UUID player)
    {
        var adrift = get(server).byPlayer.get(player);
        return adrift == null ? Hauls.NONE : adrift.hauls();
    }

    public static void changeHauls(MinecraftServer server, UUID player, UnaryOperator<Hauls> change)
    {
        change(server, player, (adrift, now) ->
        {
            adrift.setHauls(change.apply(adrift.hauls()));
            return true;
        });
    }

    public static void forget(MinecraftServer server, UUID player)
    {
        get(server).byPlayer.remove(player);
        get(server).setDirty();
    }

    private static AdriftWorlds get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static long now(MinecraftServer server)
    {
        return server.overworld().getGameTime();
    }
}
