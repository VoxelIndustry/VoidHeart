package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;

/** Gives a felled machine, or a pylon's mast and legs, a body: unseen, so many eighths of a block thick. */
public class WreckBodyBlock extends Block
{
    public static final IntegerProperty LAYERS = BlockStateProperties.LAYERS;

    private static final VoxelShape[] SHAPES = new VoxelShape[9];

    static
    {
        for (int layers = 1; layers <= 8; layers++)
            SHAPES[layers] = Block.box(0, 0, 0, 16, layers * 2, 16);
    }

    public WreckBodyBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(LAYERS, 8));
    }

    public static BlockState of(int layers)
    {
        return WreckContent.WRECK_BODY.defaultBlockState().setValue(LAYERS, layers);
    }

    /** A pylon is worked by whatever part of it is at hand. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        int out = 4;
        for (var at : BlockPos.betweenClosed(pos.offset(-out, 1 - WreckSite.Pylon.HIGH, -out), pos.offset(out, 0, out)))
        {
            if (level.getBlockEntity(at) instanceof DisruptionPylonTile pylon)
                return pylon.use(player);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(LAYERS)];
    }

    /** It draws nothing, so its shape must not darken the stone round it. */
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
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction direction)
    {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LAYERS);
    }
}
