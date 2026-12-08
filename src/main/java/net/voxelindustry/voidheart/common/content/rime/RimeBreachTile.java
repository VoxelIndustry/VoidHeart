package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.rime.BreachCycle.Phase;
import org.jspecify.annotations.Nullable;

/**
 * Follows {@link BreachCycle}: while a gust blows, the server freezes whatever stands in its stream, players and mobs alike, and the client draws it.
 * The stream runs from the breach's face until the first solid block, up to {@link #LENGTH} long.
 */
public class RimeBreachTile extends TileBase
{
    public static final int LENGTH = 8;
    /** Half the stream's width and height around the breach's middle. */
    public static final double HALF_WIDTH = 1.5;
    /** Freezing gained a tick in the stream, over vanilla thawing two a tick away from powder snow: three times powder snow's one. */
    public static final int FREEZE_PER_TICK = 5;
    /** Once fully frozen in the stream, one more point of damage on top of vanilla's every two seconds, so it hurts once a second. */
    public static final float FROZEN_DAMAGE = 1;
    private static final int FROZEN_DAMAGE_INTERVAL = 40;
    private static final int FROZEN_DAMAGE_OFFSET = 20;

    private final long seed;
    private @Nullable Phase lastPhase;

    public RimeBreachTile(BlockPos pos, BlockState state)
    {
        super(RimeContent.BREACH_TILE, pos, state);
        seed = BreachCycle.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    void tick(Level level, BlockState state)
    {
        var phase = BreachCycle.phase(seed, level.getGameTime());
        var facing = state.getValue(HorizontalDirectionalBlock.FACING);
        if (level instanceof ServerLevel server)
        {
            if (phase == Phase.BLOWING)
                freeze(server, stream(level, getBlockPos(), facing));
            return;
        }
        RimeEffects.breach(level, getBlockPos(), facing, seed, phase, lastPhase);
        lastPhase = phase;
    }

    private static void freeze(ServerLevel level, AABB stream)
    {
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, stream, entity -> entity.isAlive() && !entity.isSpectator() && entity.canFreeze()))
        {
            int required = entity.getTicksRequiredToFreeze();
            entity.setTicksFrozen(Math.min(required, entity.getTicksFrozen() + FREEZE_PER_TICK));
            if (entity.isFullyFrozen() && entity.tickCount % FROZEN_DAMAGE_INTERVAL == FROZEN_DAMAGE_OFFSET)
                entity.hurtServer(level, level.damageSources().freeze(), FROZEN_DAMAGE);
        }
    }

    /** Anything lying lower than this, like rime or a carpet, lets the stream pass over it. */
    private static final double STREAM_FLOOR = 0.25;

    /**
     * How far the stream reaches from the breach's face before a block standing into it stops it.
     */
    public static int reach(BlockGetter level, BlockPos pos, Direction facing)
    {
        var cursor = pos.mutable();
        for (int length = 0; length < LENGTH; length++)
        {
            cursor.move(facing);
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty() && shape.max(Direction.Axis.Y) > STREAM_FLOOR)
                return length;
        }
        return LENGTH;
    }

    public static AABB stream(BlockGetter level, BlockPos pos, Direction facing)
    {
        int length = reach(level, pos, facing);
        double x = pos.getX() + 0.5 + facing.getStepX() * (0.5 + length / 2.0);
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * (0.5 + length / 2.0);
        double halfX = facing.getAxis() == Direction.Axis.X ? length / 2.0 : HALF_WIDTH;
        double halfZ = facing.getAxis() == Direction.Axis.Z ? length / 2.0 : HALF_WIDTH;
        return new AABB(x - halfX, y - HALF_WIDTH, z - halfZ, x + halfX, y + HALF_WIDTH, z + halfZ);
    }
}
