package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.shores.StoneBarque;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * A length of one of the stone oars run out on the ash beside a Ferryman's barque, lying flat: its loom, or its blade at the end it points to. Low
 * enough to walk over.
 */
public class BarqueOarBlock extends Block
{
    public enum Part implements StringRepresentable
    {
        LOOM,
        BLADE;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The way the oar points out from its barque, its blade's end. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);

    /** Each part's boxes pointing north, in pixels: the loom's rounded shaft, and the blade with the loom's end running into it. */
    public static final double[][] LOOM_BOXES  = { { 7, 0, 0, 9, 3, 16 }, { 6, 0.5, 0, 10, 2.5, 16 } };
    public static final double[][] BLADE_BOXES = { { 7, 0, 11, 9, 3, 16 }, { 6, 0.5, 11, 10, 2.5, 16 }, { 5, 0, 8.5, 11, 2, 11 },
                                                   { 3, 0, 1.5, 13, 1.5, 8.5 }, { 4, 0, 0.5, 12, 1.5, 1.5 } };

    private static final Map<Direction, VoxelShape> LOOM_SHAPES  = shapes(LOOM_BOXES);
    private static final Map<Direction, VoxelShape> BLADE_SHAPES = shapes(BLADE_BOXES);

    public BarqueOarBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(PART, Part.LOOM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /** The state a barque's piece code names, its kind in the high bits and its facing in the low two. */
    public BlockState of(int code)
    {
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(code & 3))
                .setValue(PART, code >> 2 == StoneBarque.BLADE ? Part.BLADE : Part.LOOM);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return (state.getValue(PART) == Part.BLADE ? BLADE_SHAPES : LOOM_SHAPES).get(state.getValue(FACING));
    }

    /** Boxes pointing north turned to each facing, as the blockstate turns the model. */
    private static Map<Direction, VoxelShape> shapes(double[][] boxes)
    {
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var shape = Shapes.empty();
            for (double[] box : boxes)
            {
                double[] turned = turn(box, facing);
                shape = Shapes.or(shape, Block.box(turned[0], turned[1], turned[2], turned[3], turned[4], turned[5]));
            }
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }

    /** A box pointing north turned clockwise seen from above until it points to a facing. */
    public static double[] turn(double[] box, Direction facing)
    {
        double x0 = box[0], z0 = box[2], x1 = box[3], z1 = box[5];
        return switch (facing)
        {
            case EAST -> new double[] { 16 - z1, box[1], x0, 16 - z0, box[4], x1 };
            case SOUTH -> new double[] { 16 - x1, box[1], 16 - z1, 16 - x0, box[4], 16 - z0 };
            case WEST -> new double[] { z0, box[1], 16 - x1, z1, box[4], 16 - x0 };
            default -> box;
        };
    }
}
