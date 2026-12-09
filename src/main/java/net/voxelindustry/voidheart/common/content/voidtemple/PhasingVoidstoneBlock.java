package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.voidtemple.MasonryPhase.Phase;
import org.jspecify.annotations.Nullable;

/**
 * A floor tile of a Void Temple's walkways that fades, flickers and is gone a while on {@link MasonryPhase}'s clock, then comes back. Its phase is a block
 * state the server sets, so a client's collision follows the server's; while gone it is neither drawn, solid nor in the way of a look.
 */
public class PhasingVoidstoneBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);

    public PhasingVoidstoneBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PHASE, Phase.SOLID));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PHASE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(PHASE) == Phase.GONE ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(PHASE) == Phase.GONE ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state)
    {
        return state.getValue(PHASE) == Phase.SOLID ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return state.getValue(PHASE) == Phase.GONE ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new PhasingVoidstoneTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != VoidTempleContent.PHASING_VOIDSTONE_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((PhasingVoidstoneTile) tile).tick(tickLevel, tickState);
    }
}
