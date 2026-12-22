package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Roots an Armed root head threw up in a foe's way. They let their planter's side through and stop everything else, and fall apart of themselves a few
 * seconds after, dropping nothing. What touching them does is {@link GlebeThickets}'.
 */
public class GlebeThicketBlock extends Block implements EntityBlock
{
    public GlebeThicketBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new GlebeThicketTile(pos, state);
    }

    /** Its tile's renderer draws it, growing and withering. */
    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    /** Answers by who asks, whatever the kind of context: the server checks a player's move with a placement one that still carries them. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (context instanceof EntityCollisionContext asking && asking.getEntity() != null
            && level.getBlockEntity(pos) instanceof GlebeThicketTile tile && tile.passes(asking.getEntity()))
            return Shapes.empty();
        return Shapes.block();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this))
            level.scheduleTick(pos, this, GlebeBalance.THICKET_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        level.destroyBlock(pos, false);
    }
}
