package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The swarm of flesh gnats over infested ground. Its clouds are each client's own (SwarmClient); here it falls on any player flying over the flesh:
 * gliding, flying or hanging off the ground for a while. Those it bites and drags, so crossing infested land by air costs dear, and everyone near is
 * told so their clouds pour onto the flier. It lives by its invasion: over flesh whose breach has closed, though it takes long to die back, there is none.
 */
public final class Swarm
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "swarm"));

    private static final int STEP = 5;

    // How long each player has hung in the air off the ground
    private static final Map<UUID, Integer> AIRBORNE = new HashMap<>();

    private Swarm()
    {
    }

    /**
     * Tells the clients near that the swarm is biting an entity.
     */
    public record Bite(int entity) implements CustomPacketPayload
    {
        public static final Type<Bite> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "swarm_bite"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Bite> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Bite::new, Bite::entity).cast();

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The land round a living breach or infestation that its flesh, its pools and the raft its harvest spreads may cover.
     */
    public record Host(int x, int z, int radius)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Host> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Host::x,
                ByteBufCodecs.VAR_INT, Host::z,
                ByteBufCodecs.VAR_INT, Host::radius,
                Host::new);
    }

    /**
     * The land of every living breach and infestation, in the order they are kept.
     */
    static List<Host> hosts(ServerLevel level)
    {
        var hosts = new ArrayList<Host>();
        for (var breach : BreachState.get(level).all())
            if (breach.isFormed())
            {
                int radius = Math.max(lobed(BreachGrowth.reach(breach.ribs())), breach.ribs() > 0 ? InvasionBalance.POOL_REACH : 0);
                // Its harvest rafts the water it passes, far past its own flesh
                hosts.add(new Host(breach.x(), breach.z(), Math.max(radius, breach.harvestRadius() + 1)));
            }
        for (var infestation : InfestationState.get(level).all())
            hosts.add(new Host(infestation.nexus().getX(), infestation.nexus().getZ(), lobed(InvasionBalance.NEXUS_RADIUS)));
        return List.copyOf(hosts);
    }

    /**
     * How far the flesh of a reach may run with its lobes ({@link FleshFront}).
     */
    private static int lobed(int reach)
    {
        return reach * 3 / 2 + InvasionBalance.WITHER_MARGIN;
    }

    /**
     * Whether a column lies on the land of any of these.
     */
    public static boolean hosted(List<Host> hosts, int x, int z)
    {
        for (var host : hosts)
        {
            long dx = x - host.x(), dz = z - host.z();
            if (dx * dx + dz * dz <= (long) host.radius() * host.radius())
                return true;
        }
        return false;
    }

    public static void install()
    {
        PayloadTypeRegistry.clientboundPlay().register(Bite.TYPE, Bite.STREAM_CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % STEP == 0)
                tick(level);
        });
    }

    private static void tick(ServerLevel level)
    {
        var hosts = hosts(level);
        if (hosts.isEmpty())
        {
            AIRBORNE.clear();
            return;
        }
        // One who left the overworld starts a fresh hover on coming back
        AIRBORNE.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        for (var player : level.players())
        {
            int ground = hosted(hosts, player.getBlockX(), player.getBlockZ()) ? infestedGround(level, player.blockPosition()) : Integer.MIN_VALUE;
            if (ground == Integer.MIN_VALUE || player.isSpectator())
            {
                AIRBORNE.remove(player.getUUID());
                continue;
            }
            if (player.isCreative() || !flying(player, ground))
                continue;
            attack(level, player);
        }
    }

    /**
     * The height of the infested ground under a spot, or MIN_VALUE if what lies under it isn't the breach's.
     */
    public static int infestedGround(Level level, BlockPos from)
    {
        var cursor = from.mutable();
        for (int down = 0; down < InvasionBalance.SWARM_LOOK_DOWN && cursor.getY() > level.getMinY(); down++)
        {
            BlockState state = level.getBlockState(cursor);
            if (!state.isAir() && !state.is(InvasionContent.BREACH_VEIN) && !state.is(InvasionContent.BREACH_PUSTULE))
                return FleshBlocks.isFlesh(state) || state.is(InvasionContent.BREACH_ACID) ? cursor.getY() : Integer.MIN_VALUE;
            cursor.move(0, -1, 0);
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Gliding, flying, or off the ground some height for a while.
     */
    private static boolean flying(ServerPlayer player, int ground)
    {
        if (player.isFallFlying() || player.getAbilities().flying)
            return true;
        boolean high = !player.onGround() && player.getY() - ground > InvasionBalance.SWARM_HOVER_HEIGHT && !player.isInWater();
        int airborne = high ? AIRBORNE.getOrDefault(player.getUUID(), 0) + STEP : 0;
        AIRBORNE.put(player.getUUID(), airborne);
        return airborne >= InvasionBalance.SWARM_HOVER_TICKS;
    }

    private static void attack(ServerLevel level, ServerPlayer player)
    {
        var bite = new Bite(player.getId());
        ServerPlayNetworking.send(player, bite);
        for (var watcher : PlayerLookup.tracking(player))
            if (watcher != player)
                ServerPlayNetworking.send(watcher, bite);
        if (level.getGameTime() % InvasionBalance.SWARM_TICKS == 0)
            player.hurtServer(level, level.damageSources().source(DAMAGE), InvasionBalance.SWARM_DAMAGE);
        player.setDeltaMovement(player.getDeltaMovement().scale(InvasionBalance.SWARM_DRAG));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
}
