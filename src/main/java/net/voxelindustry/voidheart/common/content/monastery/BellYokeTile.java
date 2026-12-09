package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.monastery.GustCycle.Phase;
import org.jspecify.annotations.Nullable;

/**
 * Follows {@link GustCycle}: rings the bells under and around its yoke as the warning starts, and while the gust blows pushes whatever stands on the
 * terrace toward its edge. The server pushes mobs, items and projectiles; each client pushes its own player, as a player's motion is theirs to keep.
 */
public class BellYokeTile extends TileBase
{
    /** How far around the yoke its warning rings the terrace's bells. */
    public static final int BELL_REACH = 6;
    /** How far below the yoke its terrace's floor lies: the yoke tops a frame two blocks tall over it. */
    public static final int FLOOR_BELOW = 3;

    private final long seed;
    private @Nullable Phase lastPhase;

    public BellYokeTile(BlockPos pos, BlockState state)
    {
        super(MonasteryContent.YOKE_TILE, pos, state);
        seed = GustCycle.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    /** The open cell on the terrace under the yoke's frame, which the gust's reach is measured from. */
    public BlockPos floor()
    {
        return getBlockPos().below(FLOOR_BELOW - 1);
    }

    void tick(Level level, BlockState state)
    {
        long time = level.getGameTime();
        var phase = GustCycle.phase(seed, time);
        var wind = state.getValue(HorizontalDirectionalBlock.FACING);
        if (level instanceof ServerLevel server)
        {
            if (phase == Phase.WARNING && GustCycle.ticksUntilBlowing(seed, time) == GustCycle.WARNING_TICKS)
                ringBells(server);
            if (phase == Phase.BLOWING)
                pushOnServer(server, wind, GustCycle.strength(seed, time));
            return;
        }

        if (phase == Phase.BLOWING)
            pushLocalPlayers(level, wind, GustCycle.strength(seed, time));
        MonasteryEffects.yoke(level, getBlockPos(), floor(), wind, seed, phase, lastPhase);
        lastPhase = phase;
    }

    private void ringBells(ServerLevel level)
    {
        var pos = getBlockPos();
        for (var candidate : BlockPos.betweenClosed(pos.offset(-BELL_REACH, -BELL_REACH, -BELL_REACH), pos.offset(BELL_REACH, BELL_REACH, BELL_REACH)))
        {
            var state = level.getBlockState(candidate);
            if (state.getBlock() instanceof BellBlock bell)
                bell.attemptToRing(level, candidate.immutable(), null);
        }
    }

    public AABB reach()
    {
        var floor = floor();
        return new AABB(floor.getX() + 0.5 - GustWind.RADIUS, floor.getY() - GustWind.BELOW, floor.getZ() + 0.5 - GustWind.RADIUS,
                floor.getX() + 0.5 + GustWind.RADIUS, floor.getY() + GustWind.ABOVE + 1, floor.getZ() + 0.5 + GustWind.RADIUS);
    }

    /**
     * The way the wind blows over a spot, if a yoke's gust there is blowing or about to, ignoring shelter: what the Lammergeier rides on its dives.
     */
    public static @Nullable Direction gustOver(Level level, Vec3 at)
    {
        int chunkX = SectionPos.blockToSectionCoord(at.x);
        int chunkZ = SectionPos.blockToSectionCoord(at.z);
        long time = level.getGameTime();
        for (int cx = chunkX - 1; cx <= chunkX + 1; cx++)
        {
            for (int cz = chunkZ - 1; cz <= chunkZ + 1; cz++)
            {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (var tile : chunk.getBlockEntities().values())
                {
                    if (!(tile instanceof BellYokeTile yoke) || GustCycle.phase(yoke.seed, time) == Phase.CALM)
                        continue;
                    var floor = yoke.floor();
                    if (GustWind.reaches(at.x - floor.getX() - 0.5, at.y - floor.getY(), at.z - floor.getZ() - 0.5))
                        return yoke.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
                }
            }
        }
        return null;
    }

    private boolean inGust(BlockGetter level, Entity entity, Direction wind)
    {
        var floor = floor();
        if (!GustWind.reaches(entity.getX() - floor.getX() - 0.5, entity.getY() - floor.getY(), entity.getZ() - floor.getZ() - 0.5))
            return false;
        var at = entity.blockPosition();
        return !GustWind.sheltered((x, y, z) -> isSolid(level, x, y, z), at.getX(), at.getY(), at.getZ(), wind);
    }

    private static boolean isSolid(BlockGetter level, int x, int y, int z)
    {
        var pos = new BlockPos(x, y, z);
        var state = level.getBlockState(pos);
        // A frame's thin posts let the wind through, a wall does not
        return state.isCollisionShapeFullBlock(level, pos) || state.getBlock() instanceof WallBlock;
    }

    private void pushOnServer(ServerLevel level, Direction wind, float strength)
    {
        if (strength <= 0)
            return;
        for (var entity : level.getEntities((Entity) null, reach(), entity -> entity.isAlive() && !(entity instanceof Player) && !entity.isSpectator()))
        {
            if (!pushable(entity) || !inGust(level, entity, wind))
                continue;
            double along = entity.getDeltaMovement().x * wind.getStepX() + entity.getDeltaMovement().z * wind.getStepZ();
            double add = entity instanceof Projectile ? GustWind.pushProjectile(along, strength) : GustWind.push(along, strength, false);
            if (add > 0)
                entity.addDeltaMovement(new Vec3(wind.getStepX() * add, 0, wind.getStepZ() * add));
        }
    }

    private static boolean pushable(Entity entity)
    {
        if (entity instanceof LivingEntity living)
            return !living.isNoGravity() && living.isPushable();
        return entity instanceof ItemEntity || entity instanceof Projectile;
    }

    private void pushLocalPlayers(Level level, Direction wind, float strength)
    {
        if (strength <= 0)
            return;
        for (var player : level.players())
        {
            if (!player.isLocalPlayer() || player.isSpectator() || player.getAbilities().flying || !inGust(level, player, wind))
                continue;
            double along = player.getDeltaMovement().x * wind.getStepX() + player.getDeltaMovement().z * wind.getStepZ();
            double add = GustWind.push(along, strength, player.isShiftKeyDown());
            if (add > 0)
                player.addDeltaMovement(new Vec3(wind.getStepX() * add, 0, wind.getStepZ() * add));
        }
    }
}
