package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.voidtemple.MonolithGaze.Event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Watches for players in front of the monolith's eye. Each player seen keeps a {@link MonolithGaze.Watch}: a low note as the eye first finds them, and
 * once marked, every hostile mob in the room is set on them until they have been out of its sight a while. Only players are watched. The client turns
 * the eye by itself, so nothing here is synced.
 */
public class WatchingMonolithTile extends TileBase
{
    private static final int LOOK_EVERY_TICKS = 4;
    private static final int SET_ON_EVERY_TICKS = 10;
    /** What counts as the monolith's room: this far across and up or down from it. */
    private static final double ROOM_REACH = 20;
    private static final double ROOM_HEIGHT = 6;
    /** How far out from the face the eye looks from, so its own block never stands in the way. */
    private static final double EYE_OUT = 0.55;

    private final Map<UUID, MonolithGaze.Watch> watches = new HashMap<>();
    /** Each mob this monolith set on someone, and whom, so it can redirect a mob it set on a player whose mark has since run out. */
    private final Map<UUID, UUID> assigned = new HashMap<>();

    /**
     * The client's eye, eased toward the local player frame by frame: how far its pupil has turned across and up its face, from -1 to 1, how open it
     * is, from 0 to 1, and the time it was last eased at. Only the renderer touches these.
     */
    public float lookAcross, lookUp, open;
    public double easedAt = Double.NaN;

    public WatchingMonolithTile(BlockPos pos, BlockState state)
    {
        super(VoidTempleContent.WATCHING_MONOLITH_TILE, pos, state);
    }

    /** Where the eye looks out from, just in front of its face. */
    public static Vec3 eye(BlockPos pos, Direction facing)
    {
        return Vec3.atCenterOf(pos).add(facing.getStepX() * EYE_OUT, 0, facing.getStepZ() * EYE_OUT);
    }

    /**
     * Whether an eye here sees {@code target}: in front of it, in range and with nothing solid between.
     */
    public static boolean sees(BlockGetter level, BlockPos pos, Direction facing, Vec3 target)
    {
        var from = eye(pos, facing);
        if (!MonolithGaze.inView(from, facing, target))
            return false;
        var hit = level.clip(new ClipContext(from, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** Whether the player is marked by this monolith now. */
    public boolean marks(Player player)
    {
        var watch = watches.get(player.getUUID());
        return watch != null && watch.marked();
    }

    void tick(Level level, BlockState state)
    {
        if (!(level instanceof ServerLevel server))
            return;
        long time = level.getGameTime();
        var pos = getBlockPos();
        var facing = state.getValue(WatchingMonolithBlock.FACING);
        if (time % LOOK_EVERY_TICKS == 0)
        {
            var near = new java.util.HashSet<UUID>();
            for (var player : server.players())
            {
                // Measured eye to eye, as the client's eye does, so the eye never opens on a player the server doesn't watch
                if (player.isSpectator() || eye(pos, facing).distanceToSqr(player.getEyePosition()) > MonolithGaze.RANGE * MonolithGaze.RANGE)
                    continue;
                near.add(player.getUUID());
                boolean inSight = !player.isCreative() && sees(level, pos, facing, player.getEyePosition());
                var event = watches.computeIfAbsent(player.getUUID(), id -> new MonolithGaze.Watch()).update(inSight, LOOK_EVERY_TICKS);
                if (event == Event.NOTICED)
                    level.playSound(null, pos, VoidTempleSounds.MONOLITH_NOTICE, SoundSource.HOSTILE, 0.8F, 0.5F);
                else if (event == Event.MARKED)
                    level.playSound(null, pos, VoidTempleSounds.MONOLITH_MARK, SoundSource.HOSTILE, 0.6F, 0.7F);
            }
            // A player who left the level or wandered out of range is let go at once
            watches.keySet().removeIf(id -> !near.contains(id) || watches.get(id).idle());
        }
        if (time % SET_ON_EVERY_TICKS == 0)
        {
            assigned.keySet().removeIf(id -> !(server.getEntity(id) instanceof Mob mob) || !mob.isAlive());
            for (var entry : watches.entrySet())
            {
                // A player gone creative or spectator since the last look is still fading out, but no longer set upon
                if (!entry.getValue().marked() || !(server.getEntity(entry.getKey()) instanceof Player player) || player.isCreative() || player.isSpectator())
                    continue;
                setOn(server, player);
            }
        }
    }

    private void setOn(ServerLevel level, Player player)
    {
        var room = new AABB(getBlockPos()).inflate(ROOM_REACH, ROOM_HEIGHT, ROOM_REACH);
        for (var mob : level.getEntitiesOfClass(Mob.class, room, mob -> mob instanceof Enemy && mob.isAlive() && !mob.isNoAi()))
        {
            var target = mob.getTarget();
            if (target == player)
                continue;
            // A target this monolith gave it may be taken back once that player's mark has run out; one the mob found itself is left alone
            boolean expired = target instanceof Player held && held.getUUID().equals(assigned.get(mob.getUUID())) && !marks(held);
            if (target == null || !target.isAlive() || !(target instanceof Player) || expired)
            {
                mob.setTarget(player);
                assigned.put(mob.getUUID(), player.getUUID());
            }
        }
    }
}
