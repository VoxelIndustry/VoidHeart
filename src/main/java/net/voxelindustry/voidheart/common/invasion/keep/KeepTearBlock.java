package net.voxelindustry.voidheart.common.invasion.keep;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Where a keep's tear hangs in its top chamber, and what relays bind to so as to pour its suture. The slit and the bands holding it open are drawn by
 * {@link KeepTearTile}'s renderer. It can't be mined, blown up or pushed, has nothing to collide with, and {@code KeepHolding} puts it back should
 * anything take it while the keep stands.
 */
public class KeepTearBlock extends Block implements EntityBlock
{
    private static final VoxelShape SHAPE = Block.box(5, 2, 5, 11, 14, 11);

    public KeepTearBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return level.getBlockEntity(pos) instanceof KeepTearTile tear && tear.isClosed() ? Shapes.empty() : SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new KeepTearTile(pos, state);
    }
}
