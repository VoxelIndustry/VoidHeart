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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.shores.TallyField;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * A course of one of the Tallyman's stelae, a thin slab of dressed pale stone. Its face is cut with tally notches in fives, a five to a row and two rows at
 * most, the count read along the rows across the stela from its top; its top course is blank under a flat cap standing a pixel proud of both faces.
 */
public class TallyStelaBlock extends Block
{
    public enum Shoulder implements StringRepresentable
    {
        SQUARE,
        LEFT,
        RIGHT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The way its face looks. */
    public static final EnumProperty<Direction> FACING   = HorizontalDirectionalBlock.FACING;
    /** Whether a course is a head's left or right block, as seen looking at its face, or below it. */
    public static final EnumProperty<Shoulder>  SHOULDER = EnumProperty.create("shoulder", Shoulder.class);
    public static final IntegerProperty         NOTCHES  = IntegerProperty.create("notches", 0, TallyField.PER_BLOCK);

    /** A course below the head, a slab standing across a face turned north, and the head's, its body under a cap a pixel proud of both faces. */
    public static final double[][] SLAB_BOXES = { { 0, 0, 4, 16, 16, 12 } };
    public static final double[][] HEAD_BOXES = { { 0, 0, 4, 16, 14, 12 }, { 0, 14, 3, 16, 16, 13 } };

    private static final Map<Direction, VoxelShape> SLAB_SHAPES = shapes(SLAB_BOXES);
    private static final Map<Direction, VoxelShape> HEAD_SHAPES = shapes(HEAD_BOXES);

    public TallyStelaBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(SHOULDER, Shoulder.SQUARE).setValue(NOTCHES, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, SHOULDER, NOTCHES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** The state a stela code of {@link TallyField#stela} names. */
    public BlockState of(int code)
    {
        var shoulder = switch (TallyField.shoulder(code))
        {
            case TallyField.LEFT -> Shoulder.LEFT;
            case TallyField.RIGHT -> Shoulder.RIGHT;
            default -> Shoulder.SQUARE;
        };
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(code & 3)).setValue(SHOULDER, shoulder)
                .setValue(NOTCHES, Math.min(TallyField.PER_BLOCK, TallyField.notches(code)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return (state.getValue(SHOULDER) == Shoulder.SQUARE ? SLAB_SHAPES : HEAD_SHAPES).get(state.getValue(FACING));
    }

    /** Boxes for a face turned north, mirrored left for right. */
    static double[][] mirror(double[][] boxes)
    {
        var mirrored = new double[boxes.length][];
        for (int i = 0; i < boxes.length; i++)
        {
            var box = boxes[i];
            mirrored[i] = new double[] { 16 - box[3], box[1], box[2], 16 - box[0], box[4], box[5] };
        }
        return mirrored;
    }

    /** Boxes for a face turned north turned to each facing, as the blockstate turns the model. */
    static Map<Direction, VoxelShape> shapes(double[][] boxes)
    {
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        for (var facing : Direction.Plane.HORIZONTAL)
        {
            var shape = Shapes.empty();
            for (double[] box : boxes)
            {
                double[] turned = BarqueOarBlock.turn(box, facing);
                shape = Shapes.or(shape, Block.box(turned[0], turned[1], turned[2], turned[3], turned[4], turned[5]));
            }
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }
}
