package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A crack in a Salt Pits floor that firedamp seeps from. It looks like the cut salt around it, and holds the pocket of gas over it.
 */
public class FiredampSeepBlock extends Block implements EntityBlock
{
    public FiredampSeepBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new FiredampTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != SaltPitsContent.FIREDAMP_TILE)
            return null;
        if (level instanceof ServerLevel)
            return (tickLevel, pos, tickState, tile) -> ((FiredampTile) tile).tickServer((ServerLevel) tickLevel);
        return (tickLevel, pos, tickState, tile) -> ((FiredampTile) tile).tickClient(tickLevel);
    }
}
