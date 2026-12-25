package net.voxelindustry.voidheart.common.content.abysswell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Who came into the palatine halls through an Abyss Well, and by which: the shut gate behind a threshold's dais opens for them and leads back before that
 * well, whether its portal still stands or not. Whoever leaves the halls any other way, dead or carried off, no longer goes back by it.
 */
public final class WellWays extends SavedData
{
    /**
     * Where a player goes back out: before the well they came through, looking away from it.
     *
     * @param well where that well's heart stands, or null for a way saved before it was kept
     */
    public record Way(ResourceKey<Level> dimension, Vec3 outside, float yaw, @Nullable BlockPos well)
    {
        private static final Codec<Way> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Way::dimension),
                Vec3.CODEC.fieldOf("outside").forGetter(Way::outside),
                Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw),
                BlockPos.CODEC.optionalFieldOf("well").forGetter(way -> Optional.ofNullable(way.well()))
        ).apply(instance, (dimension, outside, yaw, well) -> new Way(dimension, outside, yaw, well.orElse(null))));
    }

    private static final Codec<WellWays> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Way.CODEC).xmap(WellWays::new, state -> Map.copyOf(state.ways));

    public static final SavedDataType<WellWays> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "abyss_well_ways"), WellWays::new, CODEC, null);

    private final Map<UUID, Way> ways = new HashMap<>();

    private WellWays()
    {
    }

    private WellWays(Map<UUID, Way> ways)
    {
        this.ways.putAll(ways);
    }

    public static WellWays get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Way of(UUID player)
    {
        return ways.get(player);
    }

    /** Through a well's portal, onto the dais it opens onto. */
    static boolean enter(ServerPlayer player, WellHeartTile well)
    {
        var arrival = well.arrival();
        if (arrival == null || !(well.getLevel() instanceof ServerLevel from))
            return false;
        var server = from.getServer();
        if (!VoidPalatine.arrive(player, arrival))
            return false;
        // A second heart beating as they cross goes on where they stand now
        SecondHeart.carrySequence(player);
        var state = get(server);
        state.ways.put(player.getUUID(), new Way(from.dimension(), well.outside(), well.facing().toYRot(), well.getBlockPos().immutable()));
        state.setDirty();
        return true;
    }

    /** Back out through a threshold's gate, for whoever came in through a well. */
    static boolean leave(ServerPlayer player)
    {
        var server = player.level().getServer();
        var way = get(server).of(player.getUUID());
        var level = way == null ? null : server.getLevel(way.dimension());
        if (level == null)
        {
            if (way != null)
                player.sendOverlayMessage(Component.translatable(MODID + ".abyss_well.lost"));
            return false;
        }
        out(player, level, way);
        return true;
    }

    /**
     * Throws a player out of the halls before the well they came through, and shuts its portal if it still stands. The dead stay to come back to life as
     * they will, their portal shut all the same.
     *
     * @return whether they came through a well, in a dimension that is still there
     */
    public static boolean castOut(ServerPlayer player)
    {
        var server = player.level().getServer();
        var way = get(server).of(player.getUUID());
        var level = way == null ? null : server.getLevel(way.dimension());
        if (level == null)
            return false;
        if (player.isAlive())
            out(player, level, way);
        if (way.well() != null && level.getBlockEntity(way.well()) instanceof WellHeartTile well && well.search().phase() == WellSearch.Phase.OPEN)
            well.stopSearch();
        return true;
    }

    private static void out(ServerPlayer player, ServerLevel level, Way way)
    {
        player.stopRiding();
        TeleportUtil.teleport(player, level, SecondHeart.standingSpot(player, level, way.outside()), way.yaw(), 0);
        SecondHeart.carrySequence(player);
        player.resetFallDistance();
    }

    public static void register()
    {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
        {
            if (origin.dimension().equals(VoidPalatine.WORLD_KEY))
                forgetOutside(player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> forgetOutside(newPlayer));
    }

    private static void forgetOutside(ServerPlayer player)
    {
        if (player.level().dimension().equals(VoidPalatine.WORLD_KEY))
            return;
        var state = get(player.level().getServer());
        if (state.ways.remove(player.getUUID()) != null)
            state.setDirty();
    }
}
