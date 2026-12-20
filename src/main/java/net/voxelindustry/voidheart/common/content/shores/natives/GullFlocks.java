package net.voxelindustry.voidheart.common.content.shores.natives;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.GullFlight;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlocks;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The coast's gulls as the server keeps them: each dominion's flocks, made when somebody first comes into it, where each rests and where it flies, never
 * saved. A survival player sprinting near a resting flock startles it: it rises with a clatter, which its dominion's throne takes for a sighting where it
 * rose ({@link ThroneWatch#heard}), and settles on another perch along the strand once it has wheeled. Every client in the Shores is told each flock's
 * flight and draws its birds from it.
 */
public final class GullFlocks
{
    /** How near a sprinting player startles a resting flock, across and in height, and how often that is looked for. */
    public static final double STARTLE      = 10;
    static final double        STARTLE_HIGH = 6;
    private static final int   LOOK_EVERY   = 4;
    /** How far a startled flock flies to settle again at least and at most, and among how many of the nearest perches it picks. */
    static final int           MOVE_LEAST   = 32;
    static final int           MOVE_MOST    = 160;
    static final int           CHOICES      = 3;
    /** How far the clatter of a flock rising carries, as a volume. */
    private static final float SCATTER_VOLUME = 4;

    private static final GullFlight.Flight[][] FLIGHTS = new GullFlight.Flight[VoidShores.DOMINIONS][];
    // The players in the Shores already told of every flock, so a newcomer is told once
    private static final Set<ServerPlayer> TOLD = new HashSet<>();

    private GullFlocks()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Flocks.TYPE, Flocks.STREAM_CODEC);
        ServerTickEvents.END_SERVER_TICK.register(GullFlocks::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        java.util.Arrays.fill(FLIGHTS, null);
        TOLD.clear();
    }

    private static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null)
            return;
        long now = level.getGameTime();
        var here = new HashSet<ServerPlayer>(level.players());
        TOLD.retainAll(here);
        for (var player : level.players())
        {
            int dominion = ShoresTerrain.dominionNear(player.getBlockX());
            if (FLIGHTS[dominion] == null)
            {
                flocks(level, dominion);
                broadcast(level, dominion, -1);
            }
            if (TOLD.add(player))
                ServerPlayNetworking.send(player, all());
        }
        if (now % LOOK_EVERY != 0)
            return;
        for (var player : level.players())
        {
            if (!player.isSprinting() || player.isCreative() || player.isSpectator() || !player.isAlive())
                continue;
            int dominion = ShoresTerrain.dominionNear(player.getBlockX());
            var flights = flocks(level, dominion);
            for (int index = 0; index < flights.length; index++)
            {
                var flight = flights[index];
                if (!flight.resting(now))
                    continue;
                double dx = player.getX() - (flight.toX() + 0.5), dz = player.getZ() - (flight.toZ() + 0.5);
                if (dx * dx + dz * dz <= STARTLE * STARTLE && Math.abs(player.getY() - flight.toY()) <= STARTLE_HIGH)
                    startle(level, dominion, index, now);
            }
        }
    }

    /** A dominion's flocks as they fly now, made as they first settle if nobody has been there yet. */
    public static GullFlight.Flight[] flocks(ServerLevel level, int dominion)
    {
        var flights = FLIGHTS[dominion];
        if (flights == null)
        {
            var plan = ShoresPlan.of(level.getSeed()).flocks(dominion);
            var perches = plan.perches();
            var flocks = plan.flocks();
            flights = new GullFlight.Flight[flocks.size()];
            for (int index = 0; index < flocks.size(); index++)
            {
                var flock = flocks.get(index);
                var perch = perches.get(flock.perch());
                flights[index] = GullFlight.Flight.resting(flock.seed(), flock.birds(), perch.x(), perch.y(), perch.z(), 0);
            }
            FLIGHTS[dominion] = flights;
        }
        return flights;
    }

    /**
     * Startles a resting flock now, as a sprint near it would: it rises, its throne hears where, and it flies off to settle on another perch, one of the
     * nearest few far enough off that no other flock rests on or flies to; if there is none, it comes back down where it was.
     */
    public static void startle(ServerLevel level, int dominion, int index, long now)
    {
        var flights = flocks(level, dominion);
        var flight = flights[index];
        var perches = ShoresPlan.of(level.getSeed()).flocks(dominion).perches();
        var taken = new ArrayList<ShoresFlocks.Perch>();
        for (int other = 0; other < flights.length; other++)
        {
            if (other != index)
                taken.add(new ShoresFlocks.Perch(flights[other].toX(), flights[other].toY(), flights[other].toZ()));
        }
        var choices = perches.stream()
                .filter(perch -> !taken.contains(perch))
                .filter(perch ->
                {
                    double away = Math.hypot(perch.x() - flight.toX(), perch.z() - flight.toZ());
                    return away >= MOVE_LEAST && away <= MOVE_MOST;
                })
                .sorted(Comparator.comparingDouble(perch -> Math.hypot(perch.x() - flight.toX(), perch.z() - flight.toZ())))
                .limit(CHOICES)
                .toList();
        var to = choices.isEmpty() ? new ShoresFlocks.Perch(flight.toX(), flight.toY(), flight.toZ()) : choices.get(level.getRandom().nextInt(choices.size()));
        flights[index] = flight.rise(now, to.x(), to.y(), to.z());
        broadcast(level, dominion, index);
        var rose = new BlockPos(flight.toX(), flight.toY(), flight.toZ());
        level.playSound(null, rose, VoidHeartSounds.GULLS_SCATTER, SoundSource.AMBIENT, SCATTER_VOLUME, 1);
        level.playSound(null, rose.above(3), VoidHeartSounds.GULLS_CRY, SoundSource.AMBIENT, SCATTER_VOLUME, 1);
        ThroneWatch.heard(level, dominion, rose);
    }

    /** The resting flock nearest a place in its dominion, by its index, or -1 if none rests there. */
    public static int nearestResting(ServerLevel level, int dominion, double x, double z, long now)
    {
        var flights = flocks(level, dominion);
        int best = -1;
        double nearest = Double.MAX_VALUE;
        for (int index = 0; index < flights.length; index++)
        {
            if (!flights[index].resting(now))
                continue;
            double away = Math.hypot(flights[index].toX() - x, flights[index].toZ() - z);
            if (away < nearest)
            {
                nearest = away;
                best = index;
            }
        }
        return best;
    }

    /** Lets every flock of a dominion rest on its first perch again at once, for review. */
    public static void settle(ServerLevel level, int dominion)
    {
        FLIGHTS[dominion] = null;
        flocks(level, dominion);
        broadcast(level, dominion, -1);
    }

    /** Tells every client in the Shores of one flock's flight, or a whole dominion's with -1. */
    private static void broadcast(ServerLevel level, int dominion, int index)
    {
        var flights = FLIGHTS[dominion];
        var told = new ArrayList<Flocks.Entry>();
        for (int each = 0; each < flights.length; each++)
        {
            if (index < 0 || each == index)
                told.add(new Flocks.Entry(dominion, each, flights[each]));
        }
        var payload = new Flocks(told);
        for (var player : level.players())
            ServerPlayNetworking.send(player, payload);
    }

    private static Flocks all()
    {
        var entries = new ArrayList<Flocks.Entry>();
        for (int dominion = 0; dominion < FLIGHTS.length; dominion++)
        {
            if (FLIGHTS[dominion] == null)
                continue;
            for (int index = 0; index < FLIGHTS[dominion].length; index++)
                entries.add(new Flocks.Entry(dominion, index, FLIGHTS[dominion][index]));
        }
        return new Flocks(entries);
    }

    /** The flights of some of the coast's flocks, for each client to draw from. */
    public record Flocks(List<Entry> entries) implements CustomPacketPayload
    {
        public static final Type<Flocks> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "gull_flocks"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Flocks> STREAM_CODEC = StreamCodec.of((buffer, flocks) ->
        {
            buffer.writeVarInt(flocks.entries().size());
            for (var entry : flocks.entries())
            {
                var flight = entry.flight();
                buffer.writeVarInt(entry.dominion());
                buffer.writeVarInt(entry.index());
                buffer.writeLong(flight.seed());
                buffer.writeVarInt(flight.birds());
                buffer.writeInt(flight.fromX());
                buffer.writeInt(flight.fromY());
                buffer.writeInt(flight.fromZ());
                buffer.writeInt(flight.toX());
                buffer.writeInt(flight.toY());
                buffer.writeInt(flight.toZ());
                buffer.writeLong(flight.roseAt());
                buffer.writeLong(flight.restSince());
            }
        }, buffer ->
        {
            int size = buffer.readVarInt();
            var entries = new ArrayList<Entry>(size);
            for (int each = 0; each < size; each++)
            {
                int dominion = buffer.readVarInt();
                int index = buffer.readVarInt();
                entries.add(new Entry(dominion, index, new GullFlight.Flight(buffer.readLong(), buffer.readVarInt(), buffer.readInt(), buffer.readInt(),
                        buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readLong(), buffer.readLong())));
            }
            return new Flocks(entries);
        });

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        /** One flock's flight, by its dominion and its place among that dominion's flocks. */
        public record Entry(int dominion, int index, GullFlight.Flight flight)
        {
        }
    }
}
