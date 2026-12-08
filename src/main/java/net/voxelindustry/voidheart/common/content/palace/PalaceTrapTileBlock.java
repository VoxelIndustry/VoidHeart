package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * A palace floor tile but for a hairline gilt seam round it. A player stepping on it springs its room's trap, and so does a signal from above, which is how a
 * trapped coffer standing on one gives its thief away. Creatures of the void walk over it unnoticed.
 */
public class PalaceTrapTileBlock extends Block implements EntityBlock
{
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public PalaceTrapTileBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(POWERED);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        if (level instanceof ServerLevel server && entity instanceof Player player && !player.isSpectator() && player.isAlive())
            spring(server, pos);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, @Nullable Orientation orientation, boolean movedByPiston)
    {
        if (!(level instanceof ServerLevel server))
            return;
        boolean powered = server.hasNeighborSignal(pos);
        if (powered == state.getValue(POWERED))
            return;
        server.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered)
            spring(server, pos);
    }

    public static void spring(ServerLevel level, BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof PalaceTrapTile tile)
            tile.spring(level);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new PalaceTrapTile(pos, state);
    }
}
