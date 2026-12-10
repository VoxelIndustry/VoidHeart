package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;

/**
 * Living stone the Ingrown raised from the floor. It swallows as the Writhing's walls do, and crumbles of itself a while after it rises, dropping
 * nothing. It can be broken sooner by hand.
 */
public class IngrownRidgeBlock extends Block
{
    /** Ticks either way of the crumble, so a ridge falls apart block by block rather than all at once. */
    private static final int CRUMBLE_SPREAD = 12;

    public IngrownRidgeBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this))
            level.scheduleTick(pos, this, IngrownRidge.CRUMBLE_AFTER + level.getRandom().nextInt(CRUMBLE_SPREAD));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        level.destroyBlock(pos, false);
    }
}
