package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.FittedShape;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.Map;

/** A prop the theatre's company left, turned to face the room or hung on a wall facing away from it. Candles on it still burn. */
public class TheatrePropBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final float FLAME_CHANCE = 0.35F;

    private final Map<Direction, VoxelShape> shapes;
    private final boolean onWall;
    private final TheatreProp prop;

    public TheatrePropBlock(Properties properties, TheatreProp prop)
    {
        super(properties);
        this.prop = prop;
        shapes = Shapes.rotateHorizontal(FittedShape.of(prop.boxes()));
        onWall = prop.mount() == UnderwayProp.Mount.WALL;
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    public TheatreProp prop()
    {
        return prop;
    }

    /** A small flame over each candle's wick, the wax boxes of a lit prop. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (prop.light() == 0 || random.nextFloat() > FLAME_CHANCE)
            return;
        var facing = state.getValue(FACING);
        for (var box : prop.boxes())
        {
            if (!box.texture().equals("wax"))
                continue;
            double[] tip = turned(facing, (box.x0() + box.x1()) / 32.0, (box.z0() + box.z1()) / 32.0);
            level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + tip[0], pos.getY() + box.y1() / 16.0 + 0.04, pos.getZ() + tip[1], 0, 0, 0);
        }
    }

    /** Where a point of the north facing model lies once the prop is turned to face {@code facing}. */
    static double[] turned(Direction facing, double x, double z)
    {
        return switch (facing)
        {
            case SOUTH -> new double[] { 1 - x, 1 - z };
            case EAST -> new double[] { 1 - z, x };
            case WEST -> new double[] { z, 1 - x };
            default -> new double[] { x, z };
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return shapes.get(state.getValue(FACING));
    }

    /** Whatever stands on a prop or leans on it finds its whole extent, gaps between its parts included. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos)
    {
        var shape = getShape(state, level, pos, CollisionContext.empty());
        return shape.isEmpty() ? shape : Shapes.create(shape.bounds());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var face = context.getClickedFace();
        if (onWall && face.getAxis().isHorizontal())
            return defaultBlockState().setValue(FACING, face);
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }
}
