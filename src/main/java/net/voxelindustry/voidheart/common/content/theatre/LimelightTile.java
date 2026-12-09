package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A limelight sweeping the stage. A player caught in its beam is seen: every hostile mob within {@link #ALARM_RADIUS} turns on them, and keeps them as its
 * target until {@link #SEEN_TICKS} after they leave the beam. An Understudy in it performs. Its sweep needs nothing saved, so the only state kept is who it
 * has seen lately.
 */
public class LimelightTile extends TileBase
{
    public static final double ALARM_RADIUS = 24;
    public static final int SEEN_TICKS = 100;

    private static final int CHECK_INTERVAL = 2;
    private static final int ALARM_INTERVAL = 10;

    private final Map<UUID, Long> seenUntil = new HashMap<>();

    public LimelightTile(BlockPos pos, BlockState state)
    {
        super(TheatreContent.LIMELIGHT_TILE, pos, state);
    }

    /** How hard the dungeon it stands in is, which widens its sweep; a lamp outside the dungeons sweeps as in the easiest. */
    public static int difficulty(Level level, BlockPos pos)
    {
        if (level.dimension() != VoidDungeons.WORLD_KEY)
            return 1;
        var address = DungeonAddress.at(pos.getX(), pos.getZ());
        return address == null ? 1 : address.difficulty();
    }

    public static Vec3 lens(BlockPos pos, Vec3 direction)
    {
        return new Vec3(pos.getX() + 0.5, pos.getY() + LimelightSweep.PIVOT_HEIGHT, pos.getZ() + 0.5).add(direction.scale(LimelightSweep.LENS_OFFSET));
    }

    public static Vec3 direction(Level level, BlockPos pos, BlockState state, double time)
    {
        double facingYaw = state.getValue(LimelightBlock.FACING).toYRot();
        return LimelightSweep.direction(LimelightSweep.yaw(facingYaw, time, LimelightSweep.phase(pos.asLong()), difficulty(level, pos)));
    }

    /**
     * Whether a point stands in the beam with nothing solid between it and the lens.
     */
    public static boolean lights(Level level, Vec3 lens, Vec3 direction, Vec3 point)
    {
        if (!LimelightSweep.inBeam(lens, direction, point))
            return false;
        var hit = level.clip(new ClipContext(lens, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    void tickServer(ServerLevel level, BlockState state)
    {
        long now = level.getGameTime();
        if ((now + getBlockPos().asLong()) % CHECK_INTERVAL == 0)
            look(level, state, now);
        if (!seenUntil.isEmpty() && now % ALARM_INTERVAL == 0)
            alarm(level, now);
    }

    private void look(ServerLevel level, BlockState state, long now)
    {
        var direction = direction(level, getBlockPos(), state, now);
        var lens = lens(getBlockPos(), direction);
        var reach = new AABB(lens, lens).inflate(LimelightSweep.RANGE);
        // An Understudy caught in the beam performs
        for (var understudy : level.getEntitiesOfClass(Understudy.class, reach, Understudy::isAlive))
        {
            var middle = understudy.position().add(0, understudy.getBbHeight() / 2, 0);
            if (lights(level, lens, direction, understudy.getEyePosition()) || lights(level, lens, direction, middle))
                understudy.light(now + CHECK_INTERVAL);
        }
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, reach, player -> player.isAlive() && !player.isSpectator() && !player.isCreative()))
        {
            var middle = player.position().add(0, player.getBbHeight() / 2, 0);
            if (!lights(level, lens, direction, player.getEyePosition()) && !lights(level, lens, direction, middle))
                continue;
            var before = seenUntil.put(player.getUUID(), now + SEEN_TICKS);
            if (before == null || before < now)
            {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), TheatreSounds.LIMELIGHT_CATCH, SoundSource.HOSTILE, 0.9F, 1);
                alarm(level, now);
            }
        }
    }

    private void alarm(ServerLevel level, long now)
    {
        seenUntil.values().removeIf(until -> until < now);
        for (var seen : seenUntil.keySet())
        {
            if (!(level.getPlayerByUUID(seen) instanceof ServerPlayer player) || !player.isAlive())
                continue;
            for (var mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ALARM_RADIUS), mob -> mob instanceof Enemy && mob.isAlive() && !mob.isNoAi()))
            {
                if (mob.getTarget() != player)
                    mob.setTarget(player);
            }
        }
    }
}
