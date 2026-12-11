package net.voxelindustry.voidheart.common.content.armillary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every way an armillary holds open onto the Shores, each onto the strand of one dominion with its rift beside the landing. Like the Daedalus's, they
 * hold until severed, and everyone remembers the way they came in by.
 */
public final class ShoresConnections extends SavedData implements DeepWays
{
    public static final long STABLE      = Long.MAX_VALUE;
    public static final int  SEVER_TICKS = DaedalusConnections.SEVER_TICKS;

    private static final int[] RIFT_RISES = { 0, 1, -1 };

    public record Connection(int id, ResourceKey<Level> dimension, BlockPos armillary, int dominion, long decayAt) implements DeepWays.Way
    {
        private static final Codec<Connection> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("id").forGetter(Connection::id),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Connection::dimension),
                BlockPos.CODEC.fieldOf("armillary").forGetter(Connection::armillary),
                Codec.INT.fieldOf("dominion").forGetter(Connection::dominion),
                Codec.LONG.fieldOf("decay_at").forGetter(Connection::decayAt)
        ).apply(instance, Connection::new));

        @Override
        public boolean isSevered()
        {
            return decayAt != STABLE;
        }

        Connection severed(long decayAt)
        {
            return new Connection(id, dimension, armillary, dominion, decayAt);
        }
    }

    private static final Codec<ShoresConnections> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("next_id").forGetter(state -> state.nextId),
            Connection.CODEC.listOf().fieldOf("open").forGetter(state -> List.copyOf(state.open.values())),
            Connection.CODEC.listOf().fieldOf("closed").forGetter(state -> List.copyOf(state.closed.values())),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("entries").forGetter(state -> state.entries)
    ).apply(instance, ShoresConnections::new));

    public static final SavedDataType<ShoresConnections> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "shores_connections"),
            ShoresConnections::new,
            CODEC,
            null);

    private int nextId;

    private final Map<Integer, Connection> open    = new HashMap<>();
    private final Map<Integer, Connection> closed  = new HashMap<>();
    /** Which way each player last came onto the Shores by. */
    private final Map<UUID, Integer>       entries = new HashMap<>();

    public ShoresConnections()
    {
    }

    private ShoresConnections(int nextId, List<Connection> open, List<Connection> closed, Map<UUID, Integer> entries)
    {
        this.nextId = nextId;
        open.forEach(connection -> this.open.put(connection.id(), connection));
        closed.forEach(connection -> this.closed.put(connection.id(), connection));
        this.entries.putAll(entries);
    }

    public static ShoresConnections get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Connection open(ResourceKey<Level> dimension, BlockPos armillary, ArmillaryChart.ShoresPoint point)
    {
        var connection = new Connection(nextId++, dimension, armillary, point.dominion(), STABLE);
        open.put(connection.id(), connection);
        setDirty();
        return connection;
    }

    public @Nullable Connection get(int id)
    {
        return open.get(id);
    }

    public @Nullable Integer entryOf(UUID player)
    {
        return entries.get(player);
    }

    @Override
    public @Nullable Connection way(int id)
    {
        return get(id);
    }

    @Override
    public int severTicks()
    {
        return SEVER_TICKS;
    }

    @Override
    public boolean sever(int id, long now)
    {
        return decayAt(id, now + SEVER_TICKS, true);
    }

    @Override
    public boolean decayAt(int id, long decayAt)
    {
        return decayAt(id, decayAt, false);
    }

    private boolean decayAt(int id, long decayAt, boolean onlyStable)
    {
        var connection = open.get(id);
        if (connection == null || onlyStable && connection.isSevered())
            return false;

        open.put(id, connection.severed(decayAt));
        setDirty();
        return true;
    }

    @Override
    public boolean enterBy(ServerPlayer player, int id)
    {
        return enter(player, id);
    }

    @Override
    public boolean leaveBy(ServerPlayer player, int id)
    {
        return leave(player, id);
    }

    /**
     * Onto the strand of the dominion the way opened on, facing inland, with the way back beside.
     *
     * @return false if every spot for a way back on that strand already holds another way's, and the player stays where they are
     */
    public static boolean enter(ServerPlayer player, int id)
    {
        var server = player.level().getServer();
        var connections = get(server);
        var connection = connections.get(id);
        var level = VoidShores.level(server);
        if (connection == null || level == null)
            return false;

        var rift = connections.riftSpot(level, connection);
        if (rift == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".armillary.shores.strand_crowded"));
            return false;
        }

        VoidShores.arrive(player, connection.dominion());
        var previous = connections.entries.put(player.getUUID(), id);
        connections.setDirty();
        if (previous != null && previous != id)
            connections.forgetUnused(previous);

        if (level.getBlockEntity(rift) instanceof ArmillaryRiftTile tile && tile.getConnection() == id)
            return true;
        level.setBlockAndUpdate(rift, VoidHeartBlocks.ARMILLARY_RIFT.defaultBlockState());
        if (level.getBlockEntity(rift) instanceof ArmillaryRiftTile tile)
            tile.setConnection(id);
        return true;
    }

    /**
     * Where a way's rift stands on its dominion's strand: where it already stands, else the nearest free spot along the strand from the landing. Another
     * open way's rift is never taken, since whoever came in by it goes back by whichever way it names.
     */
    private @Nullable BlockPos riftSpot(ServerLevel level, Connection connection)
    {
        var spots = new ArrayList<BlockPos>();
        for (int rise : RIFT_RISES)
        {
            for (int column = 0; column < VoidShores.RIFT_COLUMNS; column++)
                spots.add(VoidShores.riftBeside(connection.dominion(), column).above(rise));
        }

        for (var spot : spots)
        {
            if (level.getBlockEntity(spot) instanceof ArmillaryRiftTile tile && tile.getConnection() == connection.id())
                return spot;
        }
        for (var spot : spots)
        {
            if (level.getBlockState(spot).isAir())
                return spot;
        }
        // Something left on the strand must not leave the player without a way back
        for (var spot : spots)
        {
            if (!(level.getBlockEntity(spot) instanceof ArmillaryRiftTile other && get(other.getConnection()) != null))
                return spot;
        }
        return null;
    }

    public static boolean leave(ServerPlayer player, int id)
    {
        var connections = get(player.level().getServer());
        var connection = connections.get(id);
        if (connection == null)
            return false;

        connections.eject(player, connection, null);
        return true;
    }

    /**
     * A way in some other way than through an armillary leads back through none.
     */
    public static void forget(ServerPlayer player)
    {
        var connections = get(player.level().getServer());
        var id = connections.entries.remove(player.getUUID());
        if (id != null)
        {
            connections.setDirty();
            connections.forgetUnused(id);
        }
    }

    /** Whoever leaves the Shores by any other way than their own, dead or carried off, no longer goes back by it. */
    public static void onChangeLevel(ServerPlayer player, ServerLevel origin)
    {
        if (origin.dimension().equals(VoidShores.WORLD_KEY) && !onShores(player))
            forget(player);
    }

    public static void tickServer(MinecraftServer server)
    {
        if (VoidShores.level(server) == null)
            return;

        var connections = get(server);
        long now = ArmillaryConnections.now(server);
        for (var connection : List.copyOf(connections.open.values()))
        {
            if (!connection.isSevered())
                continue;

            long remaining = connection.decayAt() - now;
            var inside = new ArrayList<ServerPlayer>();
            for (var player : server.getPlayerList().getPlayers())
            {
                if (Integer.valueOf(connection.id()).equals(connections.entries.get(player.getUUID())) && onShores(player))
                    inside.add(player);
            }
            ArmillaryConnections.warn(inside, remaining);

            if (remaining <= 0)
            {
                connections.open.remove(connection.id());
                connections.closed.put(connection.id(), connection);
                connections.setDirty();
                inside.stream().filter(ServerPlayer::isAlive).forEach(player -> connections.eject(player, connection, "voidheart.connection.collapsed"));
                connections.forgetUnused(connection.id());
            }
        }
    }

    /**
     * Someone who logged out on the Shores while their way back closed is sent back like everyone else was.
     */
    public static void onJoin(ServerPlayer player)
    {
        if (!onShores(player))
            return;

        var connections = get(player.level().getServer());
        var id = connections.entries.get(player.getUUID());
        var connection = id == null ? null : connections.closed.get(id);
        if (connection != null)
            connections.eject(player, connection, "voidheart.connection.collapsed");
    }

    private static boolean onShores(ServerPlayer player)
    {
        return player.level().dimension().equals(VoidShores.WORLD_KEY);
    }

    private void eject(ServerPlayer player, Connection connection, @Nullable String message)
    {
        entries.remove(player.getUUID());
        setDirty();
        ArmillaryConnections.eject(player, connection.dimension(), connection.armillary(), message);
        forgetUnused(connection.id());
    }

    private void forgetUnused(int id)
    {
        if (closed.containsKey(id) && !entries.containsValue(id))
        {
            closed.remove(id);
            setDirty();
        }
    }
}
