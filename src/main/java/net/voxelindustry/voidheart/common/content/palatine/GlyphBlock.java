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
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.function.Predicate;

/**
 * Stone carved with one of the halls' glyphs, lit, between two incised lines. Laid in a row it reads as a frieze; stacked alone, with no glyph beside it, it turns its lines upright and reads as a column of script.
 * A stele's script scrolls: its glyphs climb the column without end, each block showing its own stretch of one long strip of them.
 */
public class GlyphBlock extends Block
{
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");
    /** How many blocks long the strip of glyphs is that a stele's script scrolls through. */
    public static final int STRIP = 16;
    /** Which block of the scrolling strip it shows, counted up from the strip's foot, or 0 where its glyph stands still, as it does laid by hand. */
    public static final IntegerProperty SCROLL = IntegerProperty.create("scroll", 0, STRIP);

    public GlyphBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(UPRIGHT, false).setValue(SCROLL, 0));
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

    /** A stele's script at a height of its column, each column starting somewhere else along the strip. */
    public static BlockState scrolling(BlockState state, int x, int y, int z)
    {
        int start = (int) Math.floorMod((x * 73428767L ^ z * 912931L) >> 4, (long) STRIP);
        return state.setValue(UPRIGHT, true).setValue(SCROLL, Math.floorMod(y + start, STRIP) + 1);
    }

    private BlockState orientedIn(BlockState state, LevelReader level, BlockPos pos)
    {
        return oriented(state, direction -> level.getBlockState(pos.relative(direction)).getBlock() instanceof GlyphBlock);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return orientedIn(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random)
    {
        return state.getValue(SCROLL) > 0 ? state : orientedIn(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(UPRIGHT, SCROLL);
    }
}
