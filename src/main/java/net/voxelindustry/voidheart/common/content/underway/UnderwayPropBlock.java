package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** What was left in the Underway, turned to face the room or hung on a wall facing away from it. No block entity, since a fort holds hundreds of them. */
public class UnderwayPropBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final Map<Direction, VoxelShape> shapes;
    private final boolean onWall;
    private final UnderwayProp prop;

    public UnderwayPropBlock(Properties properties, UnderwayProp prop)
    {
        super(properties);
        this.prop = prop;
        shapes = Shapes.rotateHorizontal(FittedShape.of(prop.boxes()));
        onWall = prop.mount() == UnderwayProp.Mount.WALL;
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    public UnderwayProp prop()
    {
        return prop;
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.phys.BlockHitResult hit)
    {
        if (prop == UnderwayProp.LINE_MAP)
        {
            if (!(level instanceof net.minecraft.server.level.ServerLevel server))
                return net.minecraft.world.InteractionResult.SUCCESS;
            return player instanceof net.minecraft.server.level.ServerPlayer reader && LineMapPayloads.read(server, pos, reader)
                    ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS;
        }
        if (prop == UnderwayProp.LEVER_FRAME)
        {
            if (!(level instanceof net.minecraft.server.level.ServerLevel server))
                return net.minecraft.world.InteractionResult.SUCCESS;
            if (!(player instanceof net.minecraft.server.level.ServerPlayer puller))
                return net.minecraft.world.InteractionResult.PASS;
            var answer = UnderwayGateOpening.pull(server, pos, puller);
            if (answer == null)
                return net.minecraft.world.InteractionResult.PASS;
            puller.sendOverlayMessage(answer);
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (!UnderwaySalvage.isHousing(prop))
            return net.minecraft.world.InteractionResult.PASS;
        if (!(level instanceof net.minecraft.server.level.ServerLevel server))
            return net.minecraft.world.InteractionResult.SUCCESS;
        return UnderwaySalvage.strip(server, pos, player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        TempleFlames.burn(prop, state.getValue(FACING), level, pos, random);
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
