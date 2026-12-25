package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.palatine.Wreck;
import org.jspecify.annotations.Nullable;

/** The block in the middle of a felled machine, which draws the whole of it. */
public class WreckBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Wreck.Kind> KIND   = EnumProperty.create("kind", Wreck.Kind.class);
    public static final EnumProperty<Direction>  FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape LOW = Block.box(0, 0, 0, 16, 10, 16);

    public WreckBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(KIND, Wreck.Kind.DRAGOON_PRONE).setValue(FACING, Direction.SOUTH));
    }

    public static BlockState of(Wreck wreck)
    {
        return WreckContent.WRECK.defaultBlockState().setValue(KIND, wreck.kind()).setValue(FACING, Direction.from2DDataValue(wreck.facing()));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return switch (state.getValue(KIND))
        {
            case DRAGOON_PRONE, DRAGOON_SUPINE, DRAGOON_HALVED -> LOW;
            default -> Shapes.block();
        };
    }

    /** It draws nothing of its own, so its shape must not darken the stone round it. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos)
    {
        return 1;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new WreckTile(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(KIND, FACING);
    }
}
