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
import net.voxelindustry.voidheart.common.world.shores.TallyField;

import java.util.Locale;
import java.util.Map;

/**
 * A course of the ledger stone at the head of a stelae field, the stelae's dressed pale stone three wide and five tall: plain courses, an open book carved
 * across two of them, one tile of its picture to a block, and a head rounded off on its shoulders over a square crown.
 */
public class LedgerStoneBlock extends Block
{
    public enum Part implements StringRepresentable
    {
        PLAIN,
        LEFT,
        RIGHT,
        CROWN,
        BOOK_0,
        BOOK_1,
        BOOK_2,
        BOOK_3,
        BOOK_4,
        BOOK_5;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean book()
        {
            return ordinal() >= BOOK_0.ordinal();
        }
    }

    /** The way its face looks. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part>      PART   = EnumProperty.create("part", Part.class);

    /**
     * Its head's left block, as seen looking at a face turned north: full at its inner edge, falling in steps to its outer one. Its right is the same
     * mirrored.
     */
    public static final double[][] LEFT_BOXES  = { { 0, 0, 0, 16, 10, 16 }, { 0, 10, 0, 13, 13, 16 }, { 0, 13, 0, 10, 15, 16 }, { 0, 15, 0, 6, 16, 16 } };
    public static final double[][] RIGHT_BOXES = TallyStelaBlock.mirror(LEFT_BOXES);

    private static final Map<Direction, VoxelShape> LEFT_SHAPES  = TallyStelaBlock.shapes(LEFT_BOXES);
    private static final Map<Direction, VoxelShape> RIGHT_SHAPES = TallyStelaBlock.shapes(RIGHT_BOXES);

    public LedgerStoneBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(PART, Part.PLAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** The state a ledger code of {@link TallyField#ledger} names. */
    public BlockState of(int code)
    {
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(code & 3)).setValue(PART, Part.values()[TallyField.part(code)]);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return switch (state.getValue(PART))
        {
            case LEFT -> LEFT_SHAPES.get(state.getValue(FACING));
            case RIGHT -> RIGHT_SHAPES.get(state.getValue(FACING));
            default -> Shapes.block();
        };
    }
}
