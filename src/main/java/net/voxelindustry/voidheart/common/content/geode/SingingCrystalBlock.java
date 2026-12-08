package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * A great resonant crystal two blocks tall that hums once a player comes near, its light swelling with each hum, and blurs and sways the view of
 * whoever stands close. Striking it silences it the only way there is: it shatters like any resonant crystal, and can set off its neighbours.
 */
public class SingingCrystalBlock extends Block implements EntityBlock
{
    public static final EnumProperty<GeodeCrystal> CRYSTAL = GeodeClusterBlock.CRYSTAL;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final IntegerProperty PULSE = IntegerProperty.create("pulse", 0, SingingPulse.LEVELS - 1);

    private static final VoxelShape LOWER_SHAPE = Block.column(10, 0, 16);
    private static final VoxelShape UPPER_SHAPE = Block.column(8, 0, 14);
    private static final int DIM_LIGHT = 6;
    private static final int LIGHT_PER_PULSE = 4;

    public SingingCrystalBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRYSTAL, GeodeCrystal.AZURIUM).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PULSE, 0));
    }

    public static int light(BlockState state)
    {
        return DIM_LIGHT + LIGHT_PER_PULSE * state.getValue(PULSE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CRYSTAL, HALF, PULSE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPE : UPPER_SHAPE;
    }

    /**
     * Set down from its item, it stands both halves tall, so only where the block above it is free.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var pos = context.getClickedPos();
        var level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context))
            return null;
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack)
    {
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER)
            return level.getBlockState(pos.below()).is(this);
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        boolean partner = state.getValue(HALF) == DoubleBlockHalf.LOWER ? direction == Direction.UP : direction == Direction.DOWN;
        if (partner && !neighbourState.is(this) || direction == Direction.DOWN && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    /**
     * Takes both halves out at once, from the top, so neither is left to break with a sound of its own.
     */
    static void removeBoth(Level level, BlockPos pos, BlockState state)
    {
        var lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        level.setBlock(lower.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, pos, state);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        var result = super.playerWillDestroy(level, pos, state, player);
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, pos, state);
        return result;
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel server)
            GeodeHazards.shatter(server, hit.getBlockPos(), state);
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit)
    {
        if (level.getBlockState(pos).is(this))
            GeodeHazards.shatter(level, pos, state);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        GeodeHazards.shatter(level, pos, state);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SingingCrystalTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != GeodeContent.SINGING_TILE || state.getValue(HALF) != DoubleBlockHalf.LOWER)
            return null;
        if (level.isClientSide())
            return (tickLevel, pos, tickState, tile) -> ((SingingCrystalTile) tile).tickClient(tickLevel);
        return (tickLevel, pos, tickState, tile) -> ((SingingCrystalTile) tile).tickServer((ServerLevel) tickLevel);
    }
}
