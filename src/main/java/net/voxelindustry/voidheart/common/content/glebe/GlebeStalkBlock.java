package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A stalk cell: one segment of a column standing on ground or on the stalk below it. The column's top segment wears a crown. */
public class GlebeStalkBlock extends GlebeCellBlock
{
    /** Whether no stalk stands on this one, so it ends its column. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public GlebeStalkBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(UNDERGROWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(TOP, UNDERGROWN);
    }

    /** The state topping its column, or not, by what stands on it. */
    public static BlockState topped(BlockState state, BlockGetter level, BlockPos pos)
    {
        return state.setValue(TOP, !(level.getBlockState(pos.above()).getBlock() instanceof GlebeStalkBlock));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random)
    {
        var updated = super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
        if (updated.getBlock() != this)
            return updated;
        if (direction == Direction.UP)
            return updated.setValue(TOP, !(neighbor.getBlock() instanceof GlebeStalkBlock));
        return withUndergrowth(updated, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = pos.below();
        var ground = level.getBlockState(below);
        return ground.getBlock() instanceof GlebeStalkBlock || ground.isFaceSturdy(level, below, Direction.UP);
    }
}
