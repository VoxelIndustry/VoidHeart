package net.voxelindustry.voidheart.common.energy.reactor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.saveddata.SavedData;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The scars failed reactors left in one level, kept until both their dead zone and their aftermath are over. Few and small, so every player in the
 * level is told all of them whenever one comes or goes.
 */
public class ReactorScars extends SavedData
{
    private record Sent(int id, int waves)
    {
        static final Codec<Sent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("id").forGetter(Sent::id),
                Codec.INT.fieldOf("waves").forGetter(Sent::waves)
        ).apply(instance, Sent::new));
    }

    private record Saved(int next, List<ReactorScar> scars, List<Sent> sent)
    {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("next", 1).forGetter(Saved::next),
                ReactorScar.CODEC.listOf().optionalFieldOf("scars", List.of()).forGetter(Saved::scars),
                Sent.CODEC.listOf().optionalFieldOf("sent", List.of()).forGetter(Saved::sent)
        ).apply(instance, Saved::new));
    }

    public static final Codec<ReactorScars> CODEC = Saved.CODEC.xmap(saved -> new ReactorScars(saved.next(), saved.scars(), saved.sent()),
            scars -> new Saved(scars.next, List.copyOf(scars.byId.values()),
                    scars.wavesSent.entrySet().stream().map(entry -> new Sent(entry.getKey(), entry.getValue())).toList()));

    public static final SavedDataType<ReactorScars> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "reactor_scars"),
            ReactorScars::new, CODEC, null);

    /** How often, in ticks, an allicium scar's dark is filed again as it spreads and draws back. */
    public static final int DARK_TICKS = 20;

    /** How often, in ticks, scars that are over are let go. */
    private static final int PRUNE_TICKS = 100;

    /** How often, in ticks, players in a dead zone are made sick again, and for how long each time. */
    private static final int SICKNESS_TICKS    = 20;
    private static final int SICKNESS_DURATION = 60;

    /**
     * Each loaded level's scars, kept apart from the saved data so the energy calls asking whether a block lies in a dead zone never touch storage.
     */
    private static final Map<ServerLevel, List<ReactorScar>> STANDING = new WeakHashMap<>();

    /** Every scar in the player's level, replacing what was sent before. */
    public record Shown(List<ReactorScar> scars) implements CustomPacketPayload
    {
        public static final Type<Shown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "reactor_scars"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(
                ReactorScar.STREAM_CODEC.apply(ByteBufCodecs.list()), Shown::scars,
                Shown::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private final Map<Integer, ReactorScar> byId = new LinkedHashMap<>();
    /** Waves of Suffering's aftermath each scar has sent. */
    private final Map<Integer, Integer> wavesSent = new LinkedHashMap<>();
    private int next;

    public ReactorScars()
    {
        this(1, List.of(), List.of());
    }

    private ReactorScars(int next, List<ReactorScar> scars, List<Sent> sent)
    {
        this.next = next;
        for (var scar : scars)
            byId.put(scar.id(), scar);
        for (var entry : sent)
            if (byId.containsKey(entry.id()))
                wavesSent.put(entry.id(), entry.waves());
    }

    public int wavesSent(ReactorScar scar)
    {
        return wavesSent.getOrDefault(scar.id(), 0);
    }

    public void sentWave(ReactorScar scar, int waves)
    {
        wavesSent.put(scar.id(), waves);
        setDirty();
    }

    public static ReactorScars get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static void registerPayloads()
    {
        PayloadTypeRegistry.clientboundPlay().register(Shown.TYPE, Shown.STREAM_CODEC);
    }

    public static void register()
    {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
        ServerLevelEvents.LOAD.register((server, level) -> get(level).stand(level));
        ServerLevelEvents.UNLOAD.register((server, level) -> STANDING.remove(level));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STANDING.clear());
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % PRUNE_TICKS == 0)
                get(level).prune(level);
            if (level.getGameTime() % SICKNESS_TICKS == 0)
                sicken(level);
            if (level.getGameTime() % DARK_TICKS == 0)
                ReactorDark.follow(level, STANDING.getOrDefault(level, List.of()), level.getGameTime(), null);
        });
    }

    /**
     * The scar whose dead zone covers the block now, or null. Cheap enough for every draw on the grid.
     */
    public static @Nullable ReactorScar deadZoneAt(ServerLevel level, int x, int y, int z)
    {
        var standing = STANDING.get(level);
        if (standing == null || standing.isEmpty())
            return null;
        var tick = level.getGameTime();
        for (var scar : standing)
            if (scar.deadCovers(x, y, z, tick))
                return scar;
        return null;
    }

    /**
     * Every scar standing in the level, the cheap way.
     */
    public static List<ReactorScar> standing(ServerLevel level)
    {
        var standing = STANDING.get(level);
        return standing == null ? List.of() : standing;
    }

    /**
     * The scar whose aftermath of that fuel covers the block now, or null.
     */
    public static @Nullable ReactorScar aftermathAt(ServerLevel level, ReactorEssence fuel, int x, int y, int z)
    {
        var standing = STANDING.get(level);
        if (standing == null || standing.isEmpty())
            return null;
        var tick = level.getGameTime();
        for (var scar : standing)
            if (scar.aftermath() == fuel && scar.aftermathCovers(x, y, z, tick))
                return scar;
        return null;
    }

    public static boolean inDeadZone(ServerLevel level, BlockPos pos)
    {
        return deadZoneAt(level, pos.getX(), pos.getY(), pos.getZ()) != null;
    }

    /**
     * Players standing in a dead zone sicken while they stay.
     */
    private static void sicken(ServerLevel level)
    {
        var standing = STANDING.get(level);
        if (standing == null || standing.isEmpty())
            return;
        for (var player : level.players())
        {
            if (player.isSpectator() || player.isCreative())
                continue;
            var feet = player.blockPosition();
            if (deadZoneAt(level, feet.getX(), feet.getY(), feet.getZ()) != null)
                player.addEffect(new MobEffectInstance(VoidHeartEffects.VOID_SICKNESS, SICKNESS_DURATION, 0, true, true));
        }
    }

    private void stand(ServerLevel level)
    {
        STANDING.put(level, List.copyOf(byId.values()));
        ReactorDark.follow(level, STANDING.get(level), level.getGameTime(), null);
        VoidGrid.markDirty(level);
    }

    /**
     * Hands out the next id, for a scar about to be added.
     */
    public int nextId()
    {
        setDirty();
        return next++;
    }

    public void add(ServerLevel level, ReactorScar scar)
    {
        byId.put(scar.id(), scar);
        next = Math.max(next, scar.id() + 1);
        setDirty();
        broadcast(level);
    }

    public Collection<ReactorScar> all()
    {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int clear(ServerLevel level)
    {
        var count = byId.size();
        byId.clear();
        wavesSent.clear();
        setDirty();
        broadcast(level);
        return count;
    }

    private void prune(ServerLevel level)
    {
        var tick = level.getGameTime();
        if (byId.values().removeIf(scar -> scar.over(tick)))
        {
            wavesSent.keySet().retainAll(byId.keySet());
            setDirty();
            broadcast(level);
        }
    }

    private void broadcast(ServerLevel level)
    {
        stand(level);
        var payload = new Shown(new ArrayList<>(byId.values()));
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static void send(ServerPlayer player)
    {
        ServerPlayNetworking.send(player, new Shown(new ArrayList<>(get(player.level()).byId.values())));
    }
}
