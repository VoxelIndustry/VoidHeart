package net.voxelindustry.voidheart.common.content.door;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSight;
import net.voxelindustry.voidheart.common.content.portalframe.PortalSightSampler;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What an open linked door shows through its doorway, as a portal does: the blocks the traveller would come out among, from either side. Every door that
 * leads somewhere near a player is sent to them, open or shut, so the far side is there the moment it opens: a void door, the door linked to it, and a
 * Rift Key's entry. The far side is taken as {@link PortalSightSampler} takes a portal's, one grid each way out of the far door, and kept for a while.
 * Each player is sent each door again once its far side may have changed, and told to forget the ones that no longer lead anywhere or are out of reach.
 */
public final class DoorSights
{
    /** How close a door must be to a player to be shown to them, in blocks. */
    public static final int RANGE = 32;
    /** How often each player's doors are looked over, in ticks. */
    private static final int SCAN_TICKS = 10;
    /** How long a far side is kept, and a door shown to a player, before either is taken or sent again, in ticks. */
    public static final int STALE_TICKS = PortalSightSampler.STALE_TICKS;
    /** A Rift Key's entry raised this recently plays its opening for whoever is sent it, in ticks. */
    private static final int RAISED_TICKS = 40;
    /** A far side no one was shown for this long is dropped. */
    private static final int FORGET_TICKS = STALE_TICKS * 10;

    public static final int OPEN_WIDTH  = 1;
    public static final int OPEN_HEIGHT = 2;
    public static final int GRID_WIDTH  = OPEN_WIDTH + 2 * PortalSight.MARGIN_ACROSS;
    public static final int GRID_HEIGHT = OPEN_HEIGHT + 2 * PortalSight.MARGIN_UP;
    private static final int CELLS = GRID_WIDTH * GRID_HEIGHT * PortalSight.DEPTH;

    /**
     * A door that leads somewhere, by its lower half, and what shows through it from each side, laid out as {@link PortalSight} lays a portal's far
     * side for a near opening facing that way.
     *
     * @param facing    the door's facing when its far side was taken, which a door turned since doesn't show
     * @param fromFront seen by someone standing on the side the door faces
     * @param fromBack  seen by someone standing behind it
     * @param raisedAt  the level's game time when the door was raised out of thin air, if just now, else {@link Long#MIN_VALUE}
     */
    public record Sight(BlockPos door, Direction facing, int[] fromFront, int[] fromBack, long raisedAt) implements CustomPacketPayload
    {
        public static final Type<Sight> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "door_sight"));

        private static final StreamCodec<io.netty.buffer.ByteBuf, int[]> GRID = PortalPayloads.Sight.CELLS.map(
                cells ->
                {
                    if (cells.length != CELLS)
                        throw new IllegalArgumentException("Door sight of " + cells.length + " cells");
                    return cells;
                },
                cells -> cells);

        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Sight::door,
                Direction.STREAM_CODEC, Sight::facing,
                GRID, Sight::fromFront,
                GRID, Sight::fromBack,
                ByteBufCodecs.VAR_LONG, Sight::raisedAt,
                Sight::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The door here no longer leads anywhere, or is out of reach.
     */
    public record Forget(BlockPos door) implements CustomPacketPayload
    {
        public static final Type<Forget> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "door_sight_forget"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Forget> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Forget::door,
                Forget::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The far door's surroundings, one grid each way out of it.
     */
    private record FarSight(Direction facing, int[] along, int[] against, long takenAt, long askedAt)
    {
        FarSight asked(long now)
        {
            return new FarSight(facing, along, against, takenAt, now);
        }

        int[] toward(Direction out)
        {
            return out == facing ? along : against;
        }
    }

    /**
     * What a door was last sent as: when, by the server's tick count, the far door it led to, its facing, and when it was raised.
     */
    private record Shown(int tick, GlobalPos far, Direction facing, long raisedAt)
    {
    }

    /**
     * The doors a player was sent, in the level they were in.
     */
    private static final class Sent
    {
        /** A respawned player is a new one, though a client respawned in the same level keeps the doors it was sent. */
        final ServerPlayer player;
        final ResourceKey<Level> level;
        final Map<BlockPos, Shown> at = new HashMap<>();

        Sent(ServerPlayer player, ResourceKey<Level> level)
        {
            this.player = player;
            this.level = level;
        }
    }

    private static final Map<GlobalPos, FarSight> FAR = new HashMap<>();
    private static final Map<UUID, Sent> SENT = new HashMap<>();
    private static final Map<GlobalPos, Long> RAISED = new HashMap<>();
    /** Far doors found not to be doors, by their level's game time, so their land isn't loaded again on every round. */
    private static final Map<GlobalPos, Long> MISSED = new HashMap<>();
    private static boolean scanSoon;

    private DoorSights()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Sight.TYPE, Sight.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Forget.TYPE, Forget.STREAM_CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            FAR.clear();
            SENT.clear();
            RAISED.clear();
            MISSED.clear();
        });
    }

    /**
     * A door was linked or raised: look the doors over on the next tick rather than at the next round.
     */
    public static void scanSoon()
    {
        scanSoon = true;
    }

    /**
     * A Rift Key raised an entry here, which those who see it should watch open.
     */
    public static void raised(ServerLevel level, BlockPos entry)
    {
        RAISED.put(GlobalPos.of(level.dimension(), entry.immutable()), level.getGameTime());
        scanSoon();
    }

    public static void tickServer(MinecraftServer server)
    {
        int tick = server.getTickCount();
        if (tick % SCAN_TICKS != 0 && !scanSoon)
            return;
        scanSoon = false;

        var voidLevel = server.getLevel(VoidHeart.VOID_WORLD_KEY);
        if (voidLevel == null)
            return;
        RAISED.entrySet().removeIf(raised ->
        {
            var level = server.getLevel(raised.getKey().dimension());
            return level == null || level.getGameTime() - raised.getValue() >= RAISED_TICKS || level.getGameTime() < raised.getValue();
        });
        FAR.entrySet().removeIf(far ->
        {
            var level = server.getLevel(far.getKey().dimension());
            return level == null || Math.abs(level.getGameTime() - far.getValue().askedAt()) >= FORGET_TICKS;
        });
        MISSED.entrySet().removeIf(missed ->
        {
            var level = server.getLevel(missed.getKey().dimension());
            return level == null || Math.abs(level.getGameTime() - missed.getValue()) >= STALE_TICKS;
        });

        var links = VoidDoorLinks.get(server);
        var rifts = RiftPairs.get(server);
        for (var player : server.getPlayerList().getPlayers())
            tickPlayer(server, voidLevel, links, rifts, player, tick);
    }

    private static void tickPlayer(MinecraftServer server, ServerLevel voidLevel, VoidDoorLinks links, RiftPairs rifts, ServerPlayer player, int tick)
    {
        var level = player.level();
        var sent = SENT.get(player.getUUID());
        // The client forgets every door when it changes level, but keeps them through a respawn in the same level: those are sent again or forgotten
        if (sent == null || sent.player != player || !sent.level.equals(level.dimension()))
        {
            var fresh = new Sent(player, level.dimension());
            if (sent != null && sent.level.equals(level.dimension()))
                sent.at.forEach((door, shown) -> fresh.at.put(door, new Shown(tick - STALE_TICKS, shown.far(), shown.facing(), shown.raisedAt())));
            sent = fresh;
            SENT.put(player.getUUID(), sent);
        }

        var leading = new HashMap<BlockPos, GlobalPos>();
        if (level == voidLevel)
        {
            links.bySource().forEach((source, voidDoor) ->
            {
                if (near(player, voidDoor))
                    leading.put(voidDoor, source);
            });
            // An open rift takes the door's way out over its link
            for (var pair : rifts.pairs())
                if (near(player, pair.door()))
                    leading.put(pair.door(), pair.entry());
        }
        else
        {
            links.bySource().forEach((source, voidDoor) ->
            {
                if (source.dimension().equals(level.dimension()) && near(player, source.pos()))
                    leading.put(source.pos(), GlobalPos.of(VoidHeart.VOID_WORLD_KEY, voidDoor));
            });
            for (var pair : rifts.pairs())
                if (pair.entry().dimension().equals(level.dimension()) && near(player, pair.entry().pos()))
                    leading.put(pair.entry().pos(), GlobalPos.of(VoidHeart.VOID_WORLD_KEY, pair.door()));
        }

        for (var door : leading.entrySet())
        {
            var near = door.getKey();
            var nearState = level.getBlockState(near);
            if (!isLowerDoor(nearState))
                continue;
            var facing = nearState.getValue(DoorBlock.FACING);
            long raisedAt = RAISED.getOrDefault(GlobalPos.of(level.dimension(), near), Long.MIN_VALUE);
            // Sent again once stale, or at once if it leads elsewhere now, was turned, or was raised again
            var shown = sent.at.get(near);
            if (shown != null && tick - shown.tick() < STALE_TICKS && tick >= shown.tick() && shown.far().equals(door.getValue()) && shown.facing() == facing
                    && (raisedAt == Long.MIN_VALUE || raisedAt == shown.raisedAt()))
                continue;
            var far = farSight(server, door.getValue());
            if (far.isEmpty())
            {
                // The far door is gone: what the client was shown of it no longer leads anywhere
                if (sent.at.remove(near) != null)
                    ServerPlayNetworking.send(player, new Forget(near.immutable()));
                continue;
            }

            var fromFront = far.get().toward(DoorCrossing.seenFrom(facing, facing, far.get().facing()));
            var fromBack = far.get().toward(DoorCrossing.seenFrom(facing.getOpposite(), facing, far.get().facing()));
            ServerPlayNetworking.send(player, new Sight(near.immutable(), facing, fromFront, fromBack, raisedAt));
            sent.at.put(near.immutable(), new Shown(tick, door.getValue(), facing, raisedAt));
        }

        sent.at.keySet().removeIf(door ->
        {
            if (leading.containsKey(door))
                return false;
            ServerPlayNetworking.send(player, new Forget(door));
            return true;
        });
    }

    private static boolean near(ServerPlayer player, BlockPos door)
    {
        return door.closerToCenterThan(player.position(), RANGE) && player.level().isLoaded(door);
    }

    private static boolean isLowerDoor(BlockState state)
    {
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    /**
     * The far door's surroundings, kept or taken now. Only loads the far door's land when nothing of it is kept yet.
     */
    private static Optional<FarSight> farSight(MinecraftServer server, GlobalPos far)
    {
        var level = server.getLevel(far.dimension());
        if (level == null)
            return Optional.empty();
        var kept = FAR.get(far);
        long age = kept == null ? -1 : level.getGameTime() - kept.takenAt();
        // A sight from ahead of this level's clock was taken in another world, so it is never kept
        if (kept != null && age >= 0 && (age < STALE_TICKS || !level.isLoaded(far.pos())))
        {
            kept = kept.asked(level.getGameTime());
            FAR.put(far, kept);
            return Optional.of(kept);
        }

        // Found no door just now: its land isn't loaded again until that is stale
        var missed = MISSED.get(far);
        if (missed != null && !level.isLoaded(far.pos()) && level.getGameTime() - missed >= 0 && level.getGameTime() - missed < STALE_TICKS)
            return Optional.empty();
        var state = level.getBlockState(far.pos());
        if (!isLowerDoor(state))
        {
            FAR.remove(far);
            MISSED.put(far, level.getGameTime());
            return Optional.empty();
        }
        MISSED.remove(far);
        var facing = state.getValue(DoorBlock.FACING);
        var middle = middle(far.pos());
        var sight = new FarSight(facing,
                PortalSightSampler.sample(level, middle, facing, GRID_WIDTH, GRID_HEIGHT),
                PortalSightSampler.sample(level, middle, facing.getOpposite(), GRID_WIDTH, GRID_HEIGHT),
                level.getGameTime(), level.getGameTime());
        FAR.put(far, sight);
        return Optional.of(sight);
    }

    /**
     * The middle of a door's doorway, halfway through its block.
     */
    public static Vec3 middle(BlockPos lower)
    {
        return new Vec3(lower.getX() + 0.5, lower.getY() + OPEN_HEIGHT / 2D, lower.getZ() + 0.5);
    }

    /**
     * For tests: forget what was kept and sent, so the next round takes and sends every door afresh.
     */
    public static void forgetAll()
    {
        FAR.clear();
        SENT.clear();
        MISSED.clear();
        scanSoon();
    }
}
