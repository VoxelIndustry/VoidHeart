package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.shores.MooringChain;

import java.util.EnumMap;
import java.util.Map;

/**
 * A block of a mooring's great chain, whose shape {@link MooringChain} says: walked along as a deck and a beam, never broken or moved, laid only by the
 * Shores' generation.
 */
public class MooringChainBlock extends Block
{
    public static final EnumProperty<MooringChain.Shape> SHAPE  = EnumProperty.create("shape", MooringChain.Shape.class);
    public static final EnumProperty<Direction>          FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final Map<MooringChain.Shape, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(MooringChain.Shape.class);

    static
    {
        for (var shape : MooringChain.Shape.values())
        {
            var turned = new EnumMap<Direction, VoxelShape>(Direction.class);
            for (var facing : Direction.Plane.HORIZONTAL)
            {
                var voxel = Shapes.empty();
                for (var box : MooringChain.boxes(shape))
                {
                    var turnedBox = turn(box, facing);
                    voxel = Shapes.or(voxel, Block.box(turnedBox.x0(), turnedBox.y0(), turnedBox.z0(), turnedBox.x1(), turnedBox.y1(), turnedBox.z1()));
                }
                turned.put(facing, voxel.optimize());
            }
            SHAPES.put(shape, turned);
        }
    }

    public MooringChainBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, MooringChain.Shape.RIM_LOW).setValue(FACING, Direction.NORTH));
    }

    /** The block a piece of the chain is laid as. */
    public BlockState of(MooringChain.Piece piece)
    {
        return defaultBlockState().setValue(SHAPE, piece.shape()).setValue(FACING, piece.shape().turns() ? piece.facing() : Direction.NORTH);
    }

    /**
     * A box laid out with its rounded corner at the north-west, turned clockwise seen from above until that corner faces the given way: north keeps it,
     * east puts it at the north-east.
     */
    public static MooringChain.Box turn(MooringChain.Box box, Direction facing)
    {
        var turned = box;
        for (int quarter = 0; quarter < (facing.get2DDataValue() + 2 & 3); quarter++)
            turned = new MooringChain.Box(16 - turned.z1(), turned.y0(), turned.x0(), 16 - turned.z0(), turned.y1(), turned.x1());
        return turned;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SHAPE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(SHAPE)).get(state.getValue(FACING));
    }
}
