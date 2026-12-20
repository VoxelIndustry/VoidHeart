package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.function.Predicate;

/**
 * Stone carved with one of the halls' glyphs, lit, between two incised lines. Laid in a row it reads as a frieze; stacked alone, with no glyph beside it, it turns its lines upright and reads as a column of script.
 */
public class GlyphBlock extends Block
{
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");

    public GlyphBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(UPRIGHT, false));
    }

    /** Upright when a glyph lies over or under it and none beside it. */
    public static BlockState oriented(BlockState state, Predicate<Direction> glyph)
    {
        boolean stacked = glyph.test(Direction.UP) || glyph.test(Direction.DOWN);
        boolean beside = false;
        for (var direction : Direction.Plane.HORIZONTAL)
            beside |= glyph.test(direction);
        return state.setValue(UPRIGHT, stacked && !beside);
    }

    private BlockState orientedIn(BlockState state, LevelReader level, BlockPos pos)
    {
        return oriented(state, direction -> level.getBlockState(pos.relative(direction)).is(this));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return orientedIn(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random)
    {
        return orientedIn(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(UPRIGHT);
    }
}
