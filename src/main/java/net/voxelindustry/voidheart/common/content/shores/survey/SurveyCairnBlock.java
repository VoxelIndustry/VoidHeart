package net.voxelindustry.voidheart.common.content.shores.survey;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * A station of the atelier's maker's survey, two blocks tall: shore stones piled in uneven courses, and out of the last of them a ranging rod standing
 * half a block over the pile, a rag tied to it streaming the way it faces, toward the next station.
 */
public class SurveyCairnBlock extends Block
{
    public static final EnumProperty<Direction>       FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF   = BlockStateProperties.DOUBLE_BLOCK_HALF;

    /** The pile's courses in the lower block, for a rag streaming north, each set a little off the one under it. */
    public static final double[][] LOWER_BOXES = {
            { 1, 0, 1, 15, 5, 14 },
            { 2, 5, 2, 14, 10, 15 },
            { 3, 10, 2, 13, 14, 13 },
            { 4, 14, 4, 12, 16, 12 } };
    /** The pile's last courses in the upper block, then its capstone. */
    public static final double[][] UPPER_BOXES = {
            { 4, 0, 4, 12, 3, 11 },
            { 5, 3, 5, 11, 6, 12 },
            { 6, 6, 6, 10, 8, 10 } };
    /** The rod, standing out of the capstone and on past the block's top. */
    public static final double[]   ROD = { 7, 8, 7, 9, 24, 9 };
    /** The rag, a sheet across the rod's side streaming north from it. */
    public static final double[]   RAG = { 8, 18, 2, 8, 23, 7 };

    private static final Map<Direction, VoxelShape> LOWER_SHAPES = SurveyShapes.shapes(LOWER_BOXES);
    private static final Map<Direction, VoxelShape> UPPER_SHAPES = SurveyShapes.shapes(SurveyShapes.with(UPPER_BOXES, SurveyShapes.clip(ROD)));

    public SurveyCairnBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPES : UPPER_SHAPES).get(state.getValue(FACING));
    }

    /** Its rag streams away from whoever sets it. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var pos = context.getClickedPos();
        var level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context))
            return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack)
    {
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random)
    {
        boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (toNeighbour == (lower ? Direction.UP : Direction.DOWN)
            && !(neighbour.is(this) && neighbour.getValue(HALF) != state.getValue(HALF)))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, toNeighbour, neighbourPos, neighbour, random);
    }

    /** Taken down from its top, it drops as from its foot, which the loot answers for, and its foot goes with it unbroken. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER)
        {
            var footPos = pos.below();
            var foot = level.getBlockState(footPos);
            if (foot.is(this) && foot.getValue(HALF) == DoubleBlockHalf.LOWER)
            {
                if (!player.preventsBlockDrops() && player.hasCorrectToolForDrops(foot))
                    dropResources(foot, level, footPos, null, player, player.getMainHandItem());
                level.setBlock(footPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, footPos, Block.getId(foot));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
