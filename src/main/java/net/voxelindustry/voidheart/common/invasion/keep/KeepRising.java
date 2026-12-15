package net.voxelindustry.voidheart.common.invasion.keep;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Raises each keep's fortress a piece at a time while its ground is loaded, as its stage allows: tells the players near when a piece starts to surface,
 * so they draw it, then at its landing sets its blocks over anything but block entities, lifting whatever stands in them, and lights its lamps one by
 * one. What is mid-rise isn't saved: a piece cut short rises again from the start.
 */
public final class KeepRising
{
    /** How far from a keep players are told of its pieces rising. */
    static final int    TELL_REACH   = 320;
    static final int    TELL_EVERY   = 20;
    /** How far round the tear the ground is read for the courtyard's height. */
    static final int    BASE_REACH   = KeepPlan.KEEP_HALF;
    static final int    LIFT_MOST    = 48;
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final Map<Long, Rising> RISING = new HashMap<>();

    private KeepRising()
    {
    }

    public static void install()
    {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> RISING.clear());
    }

    private static void tick(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
        {
            RISING.clear();
            return;
        }
        long now = level.getGameTime();
        for (var keep : keeps.sites())
        {
            if (!level.isPositionEntityTicking(new BlockPos(keep.x(), level.getSeaLevel(), keep.z())))
            {
                RISING.remove(keep.node());
                continue;
            }
            if (keep.base() == KeepBreach.NO_BASE)
            {
                keep.setBase(findBase(level, keep));
                keeps.changed();
            }
            var plan = keep.plan();
            var rising = RISING.get(keep.node());
            if (rising == null)
            {
                if (keep.raised() < due(plan, keep.stage()))
                    RISING.put(keep.node(), rising = new Rising(keep, plan.pieces().get(keep.raised()), now));
                else
                    continue;
            }
            advance(level, keep, rising, now);
        }
        RISING.keySet().removeIf(node -> keeps.get(node) == null);
    }

    private static void advance(ServerLevel level, KeepBreach keep, Rising rising, long now)
    {
        if ((now - rising.start) % TELL_EVERY == 0)
            tell(level, keep, rising);
        long ticks = now - rising.start;
        if (!rising.landed && ticks >= rising.rise.landsAt())
        {
            // Waits on every chunk under it, so landing never loads one on the tick
            if (!footprintLoaded(level, keep, rising.piece))
                return;
            land(level, keep, rising.piece);
            rising.landed = true;
        }
        var lamps = rising.piece.lamps();
        while (rising.lit < lamps.length && ticks >= rising.rise.lampLitAt(rising.lit))
            light(level, keep, lamps[rising.lit++]);
        if (ticks >= rising.rise.endsAt())
        {
            // A piece raised out of turn for review doesn't count, so the rest still rise in order
            if (rising.piece.index() == keep.raised())
            {
                keep.setRaised(keep.raised() + 1);
                KeepState.get(level).changed();
            }
            RISING.remove(keep.node());
        }
    }

    /** How many of a plan's pieces a stage has risen once it is done. */
    static int due(KeepPlan plan, KeepStage stage)
    {
        int count = 0;
        for (var piece : plan.pieces())
        {
            if (piece.stage().compareTo(stage) <= 0)
                count++;
        }
        return count;
    }

    /**
     * The height feet stand at on most of the ground round the tear, so a few trees or a pit don't lift or sink the whole.
     */
    static int findBase(ServerLevel level, KeepBreach keep)
    {
        int side = BASE_REACH * 2 + 1;
        int[] heights = new int[side * side];
        int at = 0;
        for (int dx = -BASE_REACH; dx <= BASE_REACH; dx++)
        {
            for (int dz = -BASE_REACH; dz <= BASE_REACH; dz++)
                heights[at++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, keep.x() + dx, keep.z() + dz);
        }
        Arrays.sort(heights);
        // Low enough that its top, and its tear, stand under the build limit
        return Math.min(heights[heights.length / 2], level.getMaxY() - keep.plan().span()[1]);
    }

    private static void tell(ServerLevel level, KeepBreach keep, Rising rising)
    {
        var payload = new Payload(keep.x(), keep.z(), keep.base(), keep.seed(), keep.isOutpost(), rising.piece.index(), rising.start);
        for (var player : level.players())
        {
            if (rising.told.contains(player.getUUID()))
                continue;
            double dx = player.getX() - keep.x();
            double dz = player.getZ() - keep.z();
            if (dx * dx + dz * dz > TELL_REACH * TELL_REACH)
                continue;
            ServerPlayNetworking.send(player, payload);
            rising.told.add(player.getUUID());
        }
    }

    private static boolean footprintLoaded(ServerLevel level, KeepBreach keep, KeepPiece piece)
    {
        int west = Integer.MAX_VALUE, east = Integer.MIN_VALUE, north = Integer.MAX_VALUE, south = Integer.MIN_VALUE;
        for (int at = 0; at < piece.size(); at++)
        {
            west = Math.min(west, piece.x(at));
            east = Math.max(east, piece.x(at));
            north = Math.min(north, piece.z(at));
            south = Math.max(south, piece.z(at));
        }
        var chunks = level.getChunkSource();
        for (int cx = keep.x() + west >> 4; cx <= keep.x() + east >> 4; cx++)
            for (int cz = keep.z() + north >> 4; cz <= keep.z() + south >> 4; cz++)
                if (!chunks.hasChunk(cx, cz))
                    return false;
        return true;
    }

    /** Sets a piece's blocks where it stands, leaving block entities be, then lifts whatever stood in its way out of it. */
    static void land(ServerLevel level, KeepBreach keep, KeepPiece piece)
    {
        var pos = new BlockPos.MutableBlockPos();
        var joining = new HashSet<BlockPos>();
        for (int at = 0; at < piece.size(); at++)
        {
            pos.set(keep.x() + piece.x(at), keep.base() + piece.y(at), keep.z() + piece.z(at));
            if (level.isOutsideBuildHeight(pos))
                continue;
            var existing = level.getBlockState(pos);
            if (existing.hasBlockEntity())
                continue;
            var state = KeepBlocks.state(piece.codes()[at]);
            if (existing == state)
                continue;
            level.setBlock(pos, state, PLACE_FLAGS);
            if (KeepBlocks.joins(state.getBlock()))
                joining.add(pos.immutable());
        }
        for (var joint : joining)
        {
            var state = level.getBlockState(joint);
            var shaped = Block.updateFromNeighbourShapes(state, level, joint);
            if (shaped != state)
                level.setBlock(joint, shaped, PLACE_FLAGS);
        }
        lift(level, keep, piece);
    }

    private static void lift(ServerLevel level, KeepBreach keep, KeepPiece piece)
    {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        int west = Integer.MAX_VALUE, east = Integer.MIN_VALUE, north = Integer.MAX_VALUE, south = Integer.MIN_VALUE;
        for (int at = 0; at < piece.size(); at++)
        {
            west = Math.min(west, piece.x(at));
            east = Math.max(east, piece.x(at));
            north = Math.min(north, piece.z(at));
            south = Math.max(south, piece.z(at));
            low = Math.min(low, piece.y(at));
            high = Math.max(high, piece.y(at));
        }
        var box = new AABB(keep.x() + west, keep.base() + low, keep.z() + north, keep.x() + east + 1, keep.base() + high + 1, keep.z() + south + 1);
        for (Entity entity : level.getEntities((Entity) null, box, entity -> !entity.isSpectator() && !entity.noPhysics))
        {
            for (int up = 0; up < LIFT_MOST && !level.noCollision(entity); up++)
                entity.teleportTo(entity.getX(), Math.floor(entity.getY()) + 1, entity.getZ());
        }
    }

    private static void light(ServerLevel level, KeepBreach keep, int lamp)
    {
        var pos = new BlockPos(keep.x() + KeepPlan.x(lamp), keep.base() + KeepPlan.y(lamp), keep.z() + KeepPlan.z(lamp));
        var state = level.getBlockState(pos);
        if (state.getBlock() != KeepBlocks.lamp(Direction.NORTH, false).getBlock())
            return;
        level.setBlock(pos, KeepBlocks.lamp(state.getValue(net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock.FACING), true), PLACE_FLAGS);
    }

    /** Lands every piece its stage has made due at once, its lamps lit, for review. */
    public static int raiseAll(ServerLevel level, KeepBreach keep)
    {
        if (keep.base() == KeepBreach.NO_BASE)
            keep.setBase(findBase(level, keep));
        RISING.remove(keep.node());
        var plan = keep.plan();
        int due = due(plan, keep.stage());
        int raised = 0;
        for (int index = keep.raised(); index < due; index++)
        {
            var piece = plan.pieces().get(index);
            land(level, keep, piece);
            for (int lamp : piece.lamps())
                light(level, keep, lamp);
            raised++;
        }
        keep.setRaised(Math.max(keep.raised(), due));
        KeepState.get(level).changed();
        return raised;
    }

    /** Starts the next due piece rising now, or one by its name, for review; it lands again if it already had. */
    public static boolean raise(ServerLevel level, KeepBreach keep, KeepPiece piece)
    {
        if (keep.base() == KeepBreach.NO_BASE)
            keep.setBase(findBase(level, keep));
        RISING.put(keep.node(), new Rising(keep, piece, level.getGameTime()));
        return true;
    }

    /** Forgets what has risen, so the fortress rises again over what stands, for review. */
    public static void forget(ServerLevel level, KeepBreach keep)
    {
        RISING.remove(keep.node());
        keep.setRaised(0);
        KeepState.get(level).changed();
    }

    /** The piece rising at a keep now, or null. */
    public static KeepPiece rising(KeepBreach keep)
    {
        var rising = RISING.get(keep.node());
        return rising == null ? null : rising.piece;
    }

    private static final class Rising
    {
        final KeepPiece piece;
        final long      start;
        final PieceRise rise;
        final Set<UUID> told = new HashSet<>();
        boolean landed;
        int     lit;

        Rising(KeepBreach keep, KeepPiece piece, long start)
        {
            this.piece = piece;
            this.start = start;
            rise = new PieceRise(keep.seed(), piece);
        }
    }

    /**
     * A piece of the keep at a tear's column starting to surface.
     *
     * @param base    the height feet stand at on its courtyard
     * @param outpost whether its seed lays out an outpost's plan rather than a keep's
     * @param piece   its index in the plan its seed lays out
     * @param start   the game time it started at
     */
    public record Payload(int x, int z, int base, long seed, boolean outpost, int piece, long start) implements CustomPacketPayload
    {
        public static final Type<Payload>                                TYPE  = new Type<>(Identifier.fromNamespaceAndPath(MODID, "keep_piece_rise"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Payload::x,
                ByteBufCodecs.VAR_INT, Payload::z,
                ByteBufCodecs.VAR_INT, Payload::base,
                ByteBufCodecs.VAR_LONG, Payload::seed,
                ByteBufCodecs.BOOL, Payload::outpost,
                ByteBufCodecs.VAR_INT, Payload::piece,
                ByteBufCodecs.VAR_LONG, Payload::start,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }

        public KeepPlan plan()
        {
            return outpost ? KeepPlan.outpost(seed) : KeepPlan.of(seed);
        }
    }
}
