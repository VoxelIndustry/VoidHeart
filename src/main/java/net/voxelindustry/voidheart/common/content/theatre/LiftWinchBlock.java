package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.steamlayer.tile.TileBase;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/**
 * The understage's winch. Turned, it raises the nearest lift until it is flush with the stage, a shortcut back up once found, or lowers it again.
 */
public class LiftWinchBlock extends TheatrePropBlock implements EntityBlock
{
    public LiftWinchBlock(Properties properties)
    {
        super(properties, TheatreProp.WINCH);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof Tile tile))
            return InteractionResult.SUCCESS;
        if (!tile.turn(server))
            server.playSound(null, pos, SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.8F, 0.6F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new Tile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != TheatreContent.LIFT_WINCH_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((Tile) tile).tickServer((ServerLevel) tickLevel);
    }

    /** Moves its lift a block at a time. A move cut short by unloading simply stops where it was. */
    public static class Tile extends TileBase
    {
        private static final int STEP_TICKS = 6;

        private final List<BlockPos> platform = new ArrayList<>();
        private int remaining;

        public Tile(BlockPos pos, BlockState state)
        {
            super(TheatreContent.LIFT_WINCH_TILE, pos, state);
        }

        boolean turn(ServerLevel level)
        {
            if (remaining != 0)
                return true;
            platform.clear();
            platform.addAll(findPlatform(level, getBlockPos()));
            remaining = StageLift.travel(platform, pos -> !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty());
            return remaining != 0;
        }

        static List<BlockPos> findPlatform(Level level, BlockPos winch)
        {
            int reach = StageLift.WINCH_REACH;
            BlockPos nearest = null;
            for (var pos : BlockPos.betweenClosed(winch.offset(-reach, -reach, -reach), winch.offset(reach, reach, reach)))
            {
                if (level.getBlockState(pos).getBlock() instanceof StageLiftBlock && (nearest == null || pos.distSqr(winch) < nearest.distSqr(winch)))
                    nearest = pos.immutable();
            }
            if (nearest == null)
                return List.of();
            return StageTraps.joined(nearest, pos -> level.getBlockState(pos).getBlock() instanceof StageLiftBlock, StageLift.MOST_PLATFORM);
        }

        void tickServer(ServerLevel level)
        {
            if (remaining == 0 || level.getGameTime() % STEP_TICKS != 0)
                return;
            int step = remaining > 0 ? 1 : -1;
            var lift = TheatreContent.STAGE_LIFT.defaultBlockState();
            // Boards broken since the turn stay gone, and anything set in the shaft since stops the lift where it is
            platform.removeIf(pos -> !level.getBlockState(pos).is(TheatreContent.STAGE_LIFT));
            var own = new HashSet<>(platform);
            if (platform.isEmpty() || platform.stream().map(pos -> pos.above(step)).anyMatch(next -> !own.contains(next) && !level.getBlockState(next).canBeReplaced()))
            {
                remaining = 0;
                return;
            }
            if (step > 0)
            {
                // Riders first, so the boards never close over them
                for (var rider : riders(level))
                    rider.teleportTo(rider.getX(), rider.getY() + 1, rider.getZ());
            }
            var moved = new ArrayList<BlockPos>();
            for (var pos : platform)
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (var pos : platform)
            {
                var next = pos.above(step);
                level.setBlock(next, lift, Block.UPDATE_ALL);
                moved.add(next);
            }
            platform.clear();
            platform.addAll(moved);
            remaining -= step;
            platform.stream().min(Comparator.comparingDouble(pos -> pos.distSqr(getBlockPos()))).ifPresent(pos ->
                    level.playSound(null, pos, TheatreSounds.LIFT_MOVE, SoundSource.BLOCKS, 0.8F, step > 0 ? 1.0F : 0.85F));
        }

        private List<Entity> riders(ServerLevel level)
        {
            var riders = new ArrayList<Entity>();
            for (var pos : platform)
                riders.addAll(level.getEntitiesOfClass(Entity.class, new AABB(pos.above()).expandTowards(0, 1, 0), entity -> !riders.contains(entity)));
            return riders;
        }
    }
}
