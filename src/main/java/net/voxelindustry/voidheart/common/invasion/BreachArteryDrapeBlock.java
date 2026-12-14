package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A length of artery hanging down the face of a step taller than a block, from the ledge where the higher length lies down to the climbing arm of the
 * lower one ({@link BreachArteryBlock#CLIMBS_FROM}). It stands in the lower column against the side the step rises on, a face or a corner, and each
 * runs from a little over its block's floor to as far over the next, so a stack of them meets the arm under it and the ledge's cord over it end to end.
 * A column between two higher ones carries a cord down each. It carries nothing itself: breaking it doesn't cut the cord, and it dries away with the
 * cord's column.
 */
public class BreachArteryDrapeBlock extends Block
{
    public static final Map<ArterySide, BooleanProperty> SIDES = new EnumMap<>(ArterySide.class);

    static
    {
        for (var side : ArterySide.values())
            SIDES.put(side, BooleanProperty.create(side.getSerializedName()));
    }

    private static final VoxelShape[] SHAPES = new VoxelShape[1 << ArterySide.values().length];

    public BreachArteryDrapeBlock(Properties properties)
    {
        super(properties);
        var state = stateDefinition.any();
        for (var property : SIDES.values())
            state = state.setValue(property, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        SIDES.values().forEach(builder::add);
    }

    /**
     * Whether it hangs against a side.
     */
    public static boolean hangs(BlockState state, ArterySide side)
    {
        return state.getValue(SIDES.get(side));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int key = 0;
        for (var side : ArterySide.values())
            if (hangs(state, side))
                key |= 1 << side.ordinal();
        var shape = SHAPES[key];
        if (shape == null)
        {
            shape = Shapes.empty();
            for (var side : ArterySide.values())
                if (hangs(state, side))
                    shape = Shapes.or(shape, BreachArteryBlock.climb(side, 0, 16));
            SHAPES[key] = shape.isEmpty() ? Shapes.block() : shape;
            shape = SHAPES[key];
        }
        return shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return true;
    }

    /**
     * Hanging over a column no live infestation's cord runs through any more, it dries away.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!Arteries.carried(level, pos))
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
}
