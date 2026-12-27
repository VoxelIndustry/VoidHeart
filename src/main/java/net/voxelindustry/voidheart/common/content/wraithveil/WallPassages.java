package net.voxelindustry.voidheart.common.content.wraithveil;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Cell;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Phase;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Plan;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

/**
 * The Wraith Veil tunnels open right now, each kept by whoever opened it. While one is open, the blocks it crosses have no collision for any
 * player, so they walk and climb in it with ordinary movement and the server checks their moves as usual. Each side keeps its own record of the
 * same {@link Plan} the server chose, sent to every client in the level, on its own clock, which stays open until nobody is left inside.
 * <p>
 * While a tunnel is open, every client also erases those blocks from its own copy of the world, so they neither draw nor hide the faces
 * of the blocks around them, and the marks' holes look down the tunnel to the far side. The faces of those blocks that would show from outside
 * other than through a mark, such as the grass on top of a hill the tunnel runs under, or a post or step it crosses, are drawn again on their
 * own, see {@link #shownFromOutside}, so from outside the world looks as it is. Moving through them never depends on this. The server never changes them, and sends them again at the end in case the client
 * missed a change made meanwhile.
 */
public final class WallPassages
{
    // Ticks the server keeps the tunnel past its end for a lagging client to be pushed out by itself
    private static final int    GRACE_TICKS     = 40;
    private static final double STAND_LIMIT     = 0.5;
    private static final double PUSH_SPEED      = 0.3;
    private static final float  WHISPER_VOLUME  = 0.5F;
    private static final float  EMERGE_VOLUME   = 0.6F;
    private static final float  COLLAPSE_VOLUME = 0.7F;
    // Erasing touches no neighbour and drops nothing, as it is only the client's own picture of the world
    private static final int    ERASE_FLAGS     = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final Map<UUID, Active> SERVER = new HashMap<>();
    private static final Map<UUID, Active> CLIENT = new HashMap<>();

    // By whoever opened each tunnel, so one player has one at a time
    private static final class Active
    {
        final UUID  owner;
        final Plan  plan;
        final Level level;
        // On the client, what each erased block was
        final Map<BlockPos, BlockState> erased = new HashMap<>();
        int ticks;

        Active(UUID owner, Plan plan, Level level, int ticks)
        {
            this.owner = owner;
            this.plan = plan;
            this.level = level;
            this.ticks = ticks;
        }

        Open view()
        {
            return new Open(owner, plan, ticks);
        }

        Phase phase()
        {
            return Plan.phaseAt(ticks);
        }

        /**
         * Stays open past the collapse until everyone is out, so a lagging client is never caught in stone.
         */
        boolean open()
        {
            return ticks >= WallPassagePlan.MARK_TICKS;
        }
    }

    /**
     * A tunnel as it stands: who opened it, its plan and how long since.
     */
    public record Open(UUID owner, Plan plan, int ticks)
    {
    }

    private WallPassages()
    {
    }

    public static void register()
    {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> leave(handler.getPlayer()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> catchUp(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> catchUp(player));
        ServerTickEvents.END_LEVEL_TICK.register(WallPassages::tickLevel);
        // Tunnels outlive their owners, so they go with the server, or a stale one would keep its owner from opening another in the next world
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SERVER.clear());
    }

    private static Map<UUID, Active> side(Level level)
    {
        return level.isClientSide() ? CLIENT : SERVER;
    }

    /**
     * @return the tunnel this player opened, wherever it is
     */
    private static @Nullable Active ownOf(Player player)
    {
        var map = side(player.level());
        return map.isEmpty() ? null : map.get(player.getUUID());
    }

    /**
     * @return whether this player has a tunnel of their own open, so they can't open another
     */
    public static boolean isPassing(Player player)
    {
        return ownOf(player) != null;
    }

    public static @Nullable Plan passageOf(Player player)
    {
        var active = ownOf(player);
        return active == null ? null : active.plan;
    }

    public static int ticksOf(Player player)
    {
        var active = ownOf(player);
        return active == null ? 0 : active.ticks;
    }

    /**
     * @return every tunnel the client knows of in its level
     */
    public static List<Open> openOnClient(Level level)
    {
        if (CLIENT.isEmpty())
            return List.of();
        var open = new ArrayList<Open>();
        for (var active : CLIENT.values())
            if (active.level == level)
                open.add(active.view());
        return open;
    }

    /**
     * @return the open tunnel whose blocks the player is in, where they neither suffocate nor see the inside of a wall
     */
    public static @Nullable Open insideOf(Player player)
    {
        var map = side(player.level());
        if (map.isEmpty())
            return null;
        var body = player.getBoundingBox();
        for (var active : map.values())
            if (active.level == player.level() && active.open() && active.plan.box().intersects(body))
                return active.view();
        return null;
    }

    /**
     * Asked for every block an entity collides with, so a player pays one map check while no tunnel is open.
     */
    public static boolean isPassable(@Nullable Entity entity, BlockPos pos)
    {
        if (!(entity instanceof Player player))
            return false;
        var map = side(player.level());
        if (map.isEmpty())
            return false;
        for (var active : map.values())
            if (active.level == player.level() && active.open() && active.plan.contains(pos))
                return true;
        return false;
    }

    public static boolean isInside(Player player)
    {
        return insideOf(player) != null;
    }

    /**
     * A tunnel up or down is climbed like a ladder, and so is the air under one going up.
     */
    public static boolean isClimbing(Player player)
    {
        var map = side(player.level());
        if (map.isEmpty())
            return false;
        var body = player.getBoundingBox();
        for (var active : map.values())
            if (active.level == player.level() && active.open() && active.plan.vertical() && active.plan.climbBox().intersects(body))
                return true;
        return false;
    }

    /**
     * @return the block here as it really is, even while a tunnel has erased it from this client's sight
     */
    public static BlockState trueState(Level level, BlockPos pos)
    {
        if (level.isClientSide() && !CLIENT.isEmpty())
            for (var active : CLIENT.values())
            {
                var erased = active.erased.get(pos);
                if (erased != null && active.level == level)
                    return erased;
            }
        return level.getBlockState(pos);
    }

    /**
     * @return whether this is water with nothing in it to bump into, kelp and the like included, but not a waterlogged block
     */
    private static boolean isOpenWater(Level level, BlockPos pos, BlockState state)
    {
        return state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
    }

    public static WallPassagePlan.Cells cells(Level level, Entity body)
    {
        return new WallPassagePlan.Cells()
        {
            @Override
            public Cell at(BlockPos pos)
            {
                if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos))
                    return Cell.FORBIDDEN;
                // Another's tunnel may have erased it from this client's sight, but the server plans on the true block
                var state = trueState(level, pos);
                if (!state.getFluidState().isEmpty())
                    return isOpenWater(level, pos, state) ? Cell.WATER : Cell.FORBIDDEN;
                if (state.getCollisionShape(level, pos).isEmpty())
                    return Cell.OPEN;
                // Containers and other block entities are never erased, even from sight
                if (state.is(VoidHeartBlocks.POCKET_WALL) || state.getDestroySpeed(level, pos) < 0 || state.hasBlockEntity())
                    return Cell.FORBIDDEN;
                return state.isSolidRender() && state.isCollisionShapeFullBlock(level, pos) ? Cell.SOLID : Cell.PARTIAL;
            }

            @Override
            public double standHeight(BlockPos pos)
            {
                var shape = trueState(level, pos).getCollisionShape(level, pos);
                if (shape.isEmpty())
                    return 0;
                double top = shape.max(Direction.Axis.Y);
                return top <= STAND_LIMIT ? top : 0;
            }

            @Override
            public boolean fits(Vec3 feet)
            {
                var box = body.getDimensions(Pose.STANDING).makeBoundingBox(feet);
                return level.getWorldBorder().isWithinBounds(box) && level.noCollision(body, box);
            }
        };
    }

    public static boolean canStart(Player player)
    {
        return !isPassing(player) && !player.isPassenger() && !player.isSleeping() && !player.isSpectator() && player.isAlive();
    }

    public static void begin(ServerPlayer player, Plan plan)
    {
        var level = player.level();
        SERVER.put(player.getUUID(), new Active(player.getUUID(), plan, level, 0));
        var begin = new WallPassagePayloads.Begin(player.getUUID(), plan, 0);
        for (var other : PlayerLookup.level(level))
            ServerPlayNetworking.send(other, begin);

        // The marks hold their holes open until the collapse has sealed them, then fade
        WraithStain.at(level, plan.entry(), WallPassagePlan.MARK_TICKS, WallPassagePlan.OPEN_TICKS + WallPassagePlan.COLLAPSE_TICKS);
        WraithStain.at(level, plan.exit(), WallPassagePlan.MARK_TICKS, WallPassagePlan.OPEN_TICKS + WallPassagePlan.COLLAPSE_TICKS);
        var entry = plan.entry().center();
        level.playSound(null, entry.x, entry.y, entry.z, VoidHeartSounds.WRAITH_WHISPER, SoundSource.PLAYERS, WHISPER_VOLUME, 1.2F);
    }

    /**
     * Tells a player who just came into a level of the tunnels already open there, so they can walk them too.
     */
    private static void catchUp(ServerPlayer player)
    {
        for (var active : SERVER.values())
            if (active.level == player.level())
                ServerPlayNetworking.send(player, new WallPassagePayloads.Begin(active.owner, active.plan, active.ticks));
    }

    public static void beginClient(Level level, UUID owner, Plan plan, int ticks)
    {
        var previous = CLIENT.put(owner, new Active(owner, plan, level, ticks));
        if (previous != null)
            restore(previous);
    }

    public static void endClient(UUID owner)
    {
        removeClient(owner);
    }

    /**
     * Forgets the client's tunnels on leaving a world, which goes with them.
     */
    public static void clearClient()
    {
        CLIENT.clear();
    }

    private static void removeClient(UUID owner)
    {
        var active = CLIENT.remove(owner);
        if (active != null)
            restore(active);
    }

    /**
     * Erases the tunnel's blocks from the client's world, and again any the server has sent back since.
     */
    private static void erase(Active active)
    {
        var plan = active.plan;
        for (var at : BlockPos.betweenClosed(plan.tubeMin(), plan.tubeMax()))
        {
            var current = active.level.getBlockState(at);
            // A sign or banner has nothing to bump into, so a tunnel may hold one, but erasing it would lose what it shows: it stays
            if (current.isAir() || current.hasBlockEntity())
                continue;
            // Water over a step at a mouth is outside the wall, and would leave a hole in the pool
            if (isOpenWater(active.level, at, current))
                continue;
            // Erasing it, or again after the server sent it back
            var pos = at.immutable();
            active.erased.put(pos, current);
            active.level.setBlock(pos, Blocks.AIR.defaultBlockState(), ERASE_FLAGS);
        }
    }

    /**
     * An erased block of a tunnel and the sides on which it would show from outside.
     */
    public record Shown(BlockPos pos, BlockState state, Set<Direction> sides)
    {
    }

    /**
     * @return the erased blocks of the local player's own tunnel that would show from outside, see {@link #shownFromOutside(UUID)}
     */
    public static List<Shown> shownFromOutside(Player player)
    {
        return shownFromOutside(player.getUUID());
    }

    /**
     * @return the erased blocks of the tunnel this player opened that would show from outside other than through a mark, each with the sides it
     * shows on: those toward anything outside the realm that does not hide them
     */
    public static List<Shown> shownFromOutside(UUID owner)
    {
        var active = CLIENT.get(owner);
        if (active == null || active.erased.isEmpty())
            return List.of();
        var plan = active.plan;
        var realm = plan.realm();
        var shown = new ArrayList<Shown>();
        for (var entry : active.erased.entrySet())
        {
            var pos = entry.getKey();
            var sides = EnumSet.noneOf(Direction.class);
            for (var side : Direction.values())
            {
                var next = pos.relative(side);
                if (realm.contains(Vec3.atCenterOf(next)) || onMark(plan.entry(), pos, side) || onMark(plan.exit(), pos, side))
                    continue;
                if (!trueState(active.level, next).canOcclude())
                    sides.add(side);
            }
            if (!sides.isEmpty())
                shown.add(new Shown(pos, entry.getValue(), sides));
        }
        return shown;
    }

    private static boolean onMark(WallPassagePlan.Mark mark, BlockPos pos, Direction side)
    {
        if (side != mark.face())
            return false;
        var axis = side.getAxis();
        int face = pos.get(axis) + (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
        return face == Math.round(axis.choose(mark.center().x, mark.center().y, mark.center().z));
    }

    /**
     * Puts back what was erased, unless the server has changed it since.
     */
    private static void restore(Active active)
    {
        for (var entry : active.erased.entrySet())
            if (active.level.getBlockState(entry.getKey()).isAir())
                active.level.setBlock(entry.getKey(), entry.getValue(), ERASE_FLAGS);
        active.erased.clear();
    }

    /**
     * Run at the end of each player tick on both sides, once their own movement is done.
     */
    public static void tick(Player player)
    {
        var map = side(player.level());
        if (map.isEmpty())
            return;
        if (!player.level().isClientSide())
        {
            if (insideOf(player) != null)
                player.resetFallDistance();
            return;
        }
        // Each client carries only its own player out; the others are carried by theirs
        if (player.isLocalPlayer())
            carryOut(player);
    }

    /**
     * While a tunnel collapses, whoever is still inside is carried to the nearer mouth, fast enough to be out before it closes.
     */
    private static void carryOut(Player player)
    {
        for (var active : List.copyOf(CLIENT.values()))
        {
            if (active.level != player.level() || !active.open())
                continue;
            var phase = active.phase();
            if (phase != Phase.COLLAPSING && phase != Phase.CLOSED)
                continue;
            var plan = active.plan;
            if (!plan.box().intersects(player.getBoundingBox()))
                continue;
            var target = plan.nearestEnd(player.position());
            var toTarget = target.subtract(player.position());
            int left = Math.max(1, Plan.totalTicks() - active.ticks);
            double step = Math.max(PUSH_SPEED, toTarget.length() / left);
            player.setPos(toTarget.length() <= step ? target : player.position().add(toTarget.normalize().scale(step)));
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            if (active.ticks > Plan.totalTicks() + GRACE_TICKS)
            {
                player.setPos(target);
                removeClient(active.owner);
            }
            return;
        }
    }

    /**
     * Run at the end of each level tick on the client, after its players have moved.
     */
    public static void tickClientLevel(Level level, @Nullable Player local)
    {
        if (CLIENT.isEmpty())
            return;
        for (var active : List.copyOf(CLIENT.values()))
        {
            // Left behind in a level this client has gone from
            if (active.level != level)
            {
                CLIENT.remove(active.owner);
                continue;
            }
            active.ticks++;
            if (active.open())
                erase(active);
            if (active.phase() == Phase.CLOSED && (local == null || !active.plan.box().intersects(local.getBoundingBox())))
                removeClient(active.owner);
        }
    }

    private static void tickLevel(ServerLevel level)
    {
        if (SERVER.isEmpty())
            return;
        for (var active : List.copyOf(SERVER.values()))
            if (active.level == level)
            {
                active.ticks++;
                tickServer(level, active);
            }
    }

    private static List<ServerPlayer> playersInside(ServerLevel level, Plan plan)
    {
        var box = plan.box();
        var inside = new ArrayList<ServerPlayer>();
        for (var player : level.players())
            // Spectators pass through walls anyway, and are neither waited for nor put out
            if (!player.isSpectator() && box.intersects(player.getBoundingBox()))
                inside.add(player);
        return inside;
    }

    private static void tickServer(ServerLevel level, Active active)
    {
        var plan = active.plan;
        if (active.ticks == WallPassagePlan.MARK_TICKS)
        {
            var entry = plan.entry().center();
            level.playSound(null, entry.x, entry.y, entry.z, VoidHeartSounds.WRAITH_EMERGE, SoundSource.PLAYERS, EMERGE_VOLUME, 0.7F);
        }
        if (active.ticks == WallPassagePlan.MARK_TICKS + WallPassagePlan.OPEN_TICKS)
        {
            var middle = plan.box().getCenter();
            level.playSound(null, middle.x, middle.y, middle.z, VoidHeartSounds.WRAITH_WHISPER, SoundSource.PLAYERS, COLLAPSE_VOLUME, 0.6F);
        }

        if (active.ticks < Plan.totalTicks())
            return;
        if (active.ticks == Plan.totalTicks())
            puffs(level, plan);
        var inside = playersInside(level, plan);
        if (inside.isEmpty())
            close(level, active);
        else if (active.ticks > Plan.totalTicks() + GRACE_TICKS)
            finish(level, active, inside);
    }

    /**
     * Ends a tunnel on the server and on every client in its level, which then put its blocks back.
     */
    private static void close(ServerLevel level, Active active)
    {
        SERVER.remove(active.owner);
        var end = new WallPassagePayloads.End(active.owner);
        for (var player : PlayerLookup.level(level))
        {
            ServerPlayNetworking.send(player, end);
            resend(player, active.plan);
        }
    }

    /**
     * The true blocks of a tunnel, for a client that erased them.
     */
    private static void resend(ServerPlayer player, Plan plan)
    {
        var level = player.level();
        for (var pos : BlockPos.betweenClosed(plan.tubeMin(), plan.tubeMax()))
            // A tunnel left to close with nobody near would otherwise load its chunk again to read it, and no client holds it to correct
            if (level.isLoaded(pos))
                player.connection.send(new ClientboundBlockUpdatePacket(level, pos.immutable()));
    }

    private static void puffs(ServerLevel level, Plan plan)
    {
        for (var mark : new WallPassagePlan.Mark[]{plan.entry(), plan.exit()})
        {
            var at = mark.center().add(mark.face().getStepX() * 0.3, mark.face().getStepY() * 0.3, mark.face().getStepZ() * 0.3);
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 10, 0.25, 0.4, 0.25, 0.02);
        }
    }

    /**
     * Someone leaving while inside a tunnel is put out at the nearer mouth first, so they are not saved inside the wall. A tunnel they opened
     * stays open for whoever else is in it.
     */
    private static void leave(ServerPlayer player)
    {
        var inside = insideOf(player);
        if (inside == null)
            return;
        var out = inside.plan().nearestEnd(player.position());
        player.setPos(out.x, out.y, out.z);
    }

    /**
     * Ends a tunnel some client never came out of, putting whoever is still inside out at the nearer mouth.
     */
    private static void finish(ServerLevel level, Active active, List<ServerPlayer> inside)
    {
        close(level, active);
        for (var player : inside)
        {
            var out = active.plan.nearestEnd(player.position());
            player.teleportTo(out.x, out.y, out.z);
        }
    }
}
