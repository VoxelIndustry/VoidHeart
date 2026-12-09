package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The bed of a Corrupted Forest pool, with a seep in it that floods the pool out over the ground now and then, on {@link TideClock}'s clock.
 */
public class TideSpringBlock extends Block implements EntityBlock
{
    public TideSpringBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new TideSpringTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != ForestContent.TIDE_SPRING_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((TideSpringTile) tile).tick(tickLevel);
    }
}
