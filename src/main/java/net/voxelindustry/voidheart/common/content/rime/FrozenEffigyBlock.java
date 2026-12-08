package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * A soldier of the Rime Bastion's garrison frozen into the wall, two blocks of black ice with its shape showing through. It faces the way it will step out.
 * Its lower half holds the mob and watches for players; breaking either half frees it at once.
 */
public class FrozenEffigyBlock extends HorizontalDirectionalBlock implements EntityBlock
{
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final int SHARDS = 40;
    private static final int FLAKES = 16;
    private static final float SHATTER_PITCH = 0.6F;

    public FrozenEffigyBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, HALF);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var pos = context.getClickedPos();
        if (!context.getLevel().getBlockState(pos.above()).canBeReplaced(context))
            return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@Nullable LivingEntity placer, net.minecraft.world.item.ItemStack stack)
    {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        var half = state.getValue(HALF);
        var toOther = half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        if (direction == toOther && !(neighbourState.is(this) && neighbourState.getValue(HALF) != half))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction direction)
    {
        return neighbour.is(this) || super.skipRendering(state, neighbour, direction);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (level instanceof ServerLevel server && !player.isCreative())
            shatter(server, lower(pos, state), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit)
    {
        // A blast that breaks blocks breaks the ice like a blow would, so the mob steps out rather than vanishing with it; a wind charge leaves it be
        if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK)
            shatter(level, lower(pos, state), null);
        super.onExplosionHit(state, level, pos, explosion, onHit);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new FrozenEffigyTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != RimeContent.EFFIGY_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((FrozenEffigyTile) tile).tickServer((ServerLevel) tickLevel);
    }

    private static BlockPos lower(BlockPos pos, BlockState state)
    {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    /**
     * Breaks the ice to nothing and lets the mob it held step out where it stood, turned toward whoever freed it.
     */
    public static void shatter(ServerLevel level, BlockPos lower, @Nullable Player toward)
    {
        var state = level.getBlockState(lower);
        if (!state.is(RimeContent.FROZEN_EFFIGY))
            return;
        var mob = level.getBlockEntity(lower) instanceof FrozenEffigyTile tile ? tile.mob() : FrozenEffigyTile.DEFAULT_MOB;
        var facing = state.getValue(FACING);

        level.setBlock(lower.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), lower.getX() + 0.5, lower.getY() + 1, lower.getZ() + 0.5, SHARDS, 0.3, 0.6, 0.3, 0.15);
        level.sendParticles(RimeContent.FLAKE_PARTICLE, lower.getX() + 0.5, lower.getY() + 1, lower.getZ() + 0.5, FLAKES, 0.35, 0.6, 0.35, 0.08);
        level.playSound(null, lower, VoidHeartSounds.EFFIGY_SHATTER, SoundSource.BLOCKS, 1.2F, SHATTER_PITCH);

        free(level, lower, facing, mob, toward);
    }

    private static void free(ServerLevel level, BlockPos at, Direction facing, DungeonMob mob, @Nullable Player toward)
    {
        var entity = DungeonMobSpawner.type(mob).create(level, EntitySpawnReason.TRIGGERED);
        if (entity == null)
            return;
        float yaw = facing.toYRot();
        entity.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        entity.setPersistenceRequired();
        entity.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.TRIGGERED, null);
        level.addFreshEntity(entity);
        entity.playAmbientSound();

        var target = toward != null ? toward : level.getNearestPlayer(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, FrozenEffigyTile.WAKE_RANGE * 2,
                EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        if (target != null)
            entity.setTarget(target);
    }
}
