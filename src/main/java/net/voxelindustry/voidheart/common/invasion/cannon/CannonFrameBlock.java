package net.voxelindustry.voidheart.common.invasion.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block of a Contravoid Cannon's base round its middle. What is done to it is done to the cannon; without a cannon beside it, it is gone.
 */
public class CannonFrameBlock extends Block
{
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 10, 16);

    public CannonFrameBlock(Properties properties)
    {
        super(properties);
    }

    /**
     * The cannon's middle this frame belongs to, if one stands beside it.
     */
    static @Nullable BlockPos master(BlockGetter level, BlockPos pos)
    {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if ((dx != 0 || dz != 0) && level.getBlockState(pos.offset(dx, 0, dz)).is(CannonContent.CONTRAVOID_CANNON))
                    return pos.offset(dx, 0, dz);
        return null;
    }

    /**
     * Whether a frame stands at a spot and belongs to the cannon at another, which it never hides from its relays, whatever side they stand on.
     */
    public static boolean isFrameOf(BlockGetter level, BlockPos pos, BlockPos cannon)
    {
        return level.getBlockState(pos).is(CannonContent.CANNON_FRAME) && cannon.equals(master(level, pos));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var master = master(level, pos);
        return master == null ? InteractionResult.PASS : ContravoidCannonBlock.use(level, master, player);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (master(level, pos) == null)
            level.removeBlock(pos, false);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }
}
